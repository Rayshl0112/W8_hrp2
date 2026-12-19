package hotel.data;

import hotel.model.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DataStore {

    private static final String DB_URL = "jdbc:sqlite:hotel.db";
    private static DataStore instance;

    public static synchronized DataStore get() {
        if (instance == null) instance = new DataStore();
        return instance;
    }

    private final Connection conn;
    private final List<Room> rooms = new ArrayList<>();
    private final List<Booking> bookings = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();

    private DataStore() {
        try {
            conn = DriverManager.getConnection(DB_URL);
            try (Statement st = conn.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            createSchema();
            if (isEmpty("hotel_manager")) seed();
            load();
        } catch (SQLException e) {
            throw new DatabaseException("Unable to connect to the hotel database: " + e.getMessage(), e);
        }
    }

    public User authenticate(String username, String password) {
        String sql = "SELECT manager_id, username, password_hash, full_name, role FROM hotel_manager "
                + "WHERE lower(username) = lower(?) AND password_hash = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, sha256(password));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new User(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Login query failed: " + e.getMessage(), e);
        }
    }

    public List<Room> getRooms() { return rooms; }
    public List<Payment> getPayments() { return payments; }
    public List<Booking> getBookings() { return bookings; }

    public Room findRoom(int roomId) {
        for (Room r : rooms) if (r.getRoomId() == roomId) return r;
        return null;
    }

    public Booking getActiveBooking(int roomId) {
        Booking found = null;
        for (Booking b : bookings) {
            if (b.getRoomId() == roomId && b.isActive()) found = b;
        }
        return found;
    }

    public void updateRoomStatus(Room room, Occupancy occupancy, Cleanliness cleanliness) {
        try {
            saveRoom(room.getRoomId(), occupancy, cleanliness);
            room.setOccupancyStatus(occupancy);
            room.setCleanlinessStatus(cleanliness);
        } catch (SQLException e) {
            throw new DatabaseException("Unable to save room status: " + e.getMessage(), e);
        }
    }

    public Booking createBooking(Room room, String contact, List<String> names,
                                 LocalDate in, LocalDate out, User by) {
        if (room.getOccupancyStatus() == Occupancy.OCCUPIED) {
            throw new IllegalStateException("Room " + room.getRoomNumber() + " is already occupied.");
        }
        try {
            conn.setAutoCommit(false);
            int guestId = insert("INSERT INTO guest (full_name, contact_number) VALUES (?, ?)",
                    names.get(0), contact);
            int bookingId = insert("INSERT INTO booking (manager_id, room_id, guest_id, check_in_date, "
                            + "check_out_date, booking_status) VALUES (?, ?, ?, ?, ?, ?)",
                    by.getUserId(), room.getRoomId(), guestId, in.toString(), out.toString(),
                    BookingStatus.PENDING.toString());
            Booking b = new Booking(bookingId, room.getRoomId(), guestId, by.getUserId(), in, out);
            for (String name : names) {
                int occupantId = insert("INSERT INTO booking_occupant (booking_id, full_name) VALUES (?, ?)",
                        bookingId, name);
                b.getOccupants().add(new Occupant(occupantId, bookingId, name, null));
            }
            saveRoom(room.getRoomId(), Occupancy.OCCUPIED, room.getCleanlinessStatus());
            conn.commit();
            room.setOccupancyStatus(Occupancy.OCCUPIED);
            bookings.add(b);
            return b;
        } catch (SQLException e) {
            rollback();
            throw new DatabaseException("Unable to create booking: " + e.getMessage(), e);
        } finally {
            restoreAutoCommit();
        }
    }

    public Payment recordPayment(Booking b, double amount, String method) {
        LocalDateTime now = LocalDateTime.now();
        String code = "HMS-" + DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.now())
                + "-" + String.format("%04d", b.getBookingId());
        BookingStatus status = b.getBookingStatus() == BookingStatus.PENDING
                ? BookingStatus.CONFIRMED : b.getBookingStatus();
        try {
            conn.setAutoCommit(false);
            int paymentId = insert("INSERT INTO payment (booking_id, amount, payment_method, payment_status, "
                            + "payment_date) VALUES (?, ?, ?, ?, ?)",
                    b.getBookingId(), amount, method, PaymentStatus.PAID.toString(), Timestamp.valueOf(now).toString());
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE booking SET confirmation_code = ?, booking_status = ? WHERE booking_id = ?")) {
                ps.setString(1, code);
                ps.setString(2, status.toString());
                ps.setInt(3, b.getBookingId());
                ps.executeUpdate();
            }
            conn.commit();
            Payment p = new Payment(paymentId, b.getBookingId(), amount, method, PaymentStatus.PAID, now);
            payments.add(p);
            b.setPayment(p);
            b.setConfirmationCode(code);
            b.setBookingStatus(status);
            return p;
        } catch (SQLException e) {
            rollback();
            throw new DatabaseException("Unable to record payment: " + e.getMessage(), e);
        } finally {
            restoreAutoCommit();
        }
    }

    public void updateBookingStatus(Booking b, BookingStatus status) {
        Room room = findRoom(b.getRoomId());
        Occupancy occupancy = room.getOccupancyStatus();
        Cleanliness cleanliness = room.getCleanlinessStatus();
        boolean refund = false;
        switch (status) {
            case CHECKED_IN:
                occupancy = Occupancy.OCCUPIED;
                break;
            case COMPLETED:
                occupancy = Occupancy.UNOCCUPIED;
                cleanliness = Cleanliness.DIRTY;
                break;
            case CANCELLED:
                occupancy = Occupancy.UNOCCUPIED;
                refund = b.getPayment() != null && b.getPayment().getPaymentStatus() == PaymentStatus.PAID;
                break;
            default:
                break;
        }
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE booking SET booking_status = ? WHERE booking_id = ?")) {
                ps.setString(1, status.toString());
                ps.setInt(2, b.getBookingId());
                ps.executeUpdate();
            }
            saveRoom(room.getRoomId(), occupancy, cleanliness);
            if (refund) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE payment SET payment_status = ? WHERE payment_id = ?")) {
                    ps.setString(1, PaymentStatus.REFUNDED.toString());
                    ps.setInt(2, b.getPayment().getPaymentId());
                    ps.executeUpdate();
                }
            }
            conn.commit();
            b.setBookingStatus(status);
            room.setOccupancyStatus(occupancy);
            room.setCleanlinessStatus(cleanliness);
            if (refund) b.getPayment().setPaymentStatus(PaymentStatus.REFUNDED);
        } catch (SQLException e) {
            rollback();
            throw new DatabaseException("Unable to update booking status: " + e.getMessage(), e);
        } finally {
            restoreAutoCommit();
        }
    }

    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void createSchema() throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS hotel_manager ("
                    + "manager_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "username TEXT NOT NULL UNIQUE, "
                    + "password_hash TEXT NOT NULL, "
                    + "full_name TEXT NOT NULL, "
                    + "email TEXT, "
                    + "role TEXT NOT NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS guest ("
                    + "guest_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "full_name TEXT NOT NULL, "
                    + "contact_number TEXT, "
                    + "email TEXT)");
            st.execute("CREATE TABLE IF NOT EXISTS room ("
                    + "room_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "room_number TEXT NOT NULL UNIQUE, "
                    + "room_type TEXT NOT NULL, "
                    + "floor_number INTEGER NOT NULL, "
                    + "price_per_night REAL NOT NULL, "
                    + "occupancy_status TEXT NOT NULL DEFAULT 'Unoccupied' "
                    + "CHECK (occupancy_status IN ('Occupied', 'Unoccupied')), "
                    + "cleanliness_status TEXT NOT NULL DEFAULT 'Clean' "
                    + "CHECK (cleanliness_status IN ('Clean', 'Dirty')))");
            st.execute("CREATE TABLE IF NOT EXISTS booking ("
                    + "booking_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "manager_id INTEGER NOT NULL REFERENCES hotel_manager(manager_id), "
                    + "room_id INTEGER NOT NULL REFERENCES room(room_id), "
                    + "guest_id INTEGER NOT NULL REFERENCES guest(guest_id), "
                    + "check_in_date TEXT NOT NULL, "
                    + "check_out_date TEXT NOT NULL, "
                    + "booking_status TEXT NOT NULL DEFAULT 'Pending' "
                    + "CHECK (booking_status IN ('Pending', 'Confirmed', 'Checked-In', 'Completed', 'Cancelled')), "
                    + "confirmation_code TEXT)");
            st.execute("CREATE TABLE IF NOT EXISTS booking_occupant ("
                    + "occupant_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "booking_id INTEGER NOT NULL REFERENCES booking(booking_id), "
                    + "full_name TEXT NOT NULL, "
                    + "age_or_id_ref TEXT)");
            st.execute("CREATE TABLE IF NOT EXISTS payment ("
                    + "payment_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "booking_id INTEGER NOT NULL REFERENCES booking(booking_id), "
                    + "amount REAL NOT NULL, "
                    + "payment_method TEXT NOT NULL, "
                    + "payment_status TEXT NOT NULL DEFAULT 'Pending' "
                    + "CHECK (payment_status IN ('Pending', 'Paid', 'Refunded')), "
                    + "payment_date TEXT NOT NULL)");
        }
    }

    private boolean isEmpty(String table) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    private void load() throws SQLException {
        rooms.clear();
        bookings.clear();
        payments.clear();
        Map<Integer, Booking> byId = new HashMap<>();

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT room_id, room_number, room_type, floor_number, "
                     + "price_per_night, occupancy_status, cleanliness_status FROM room ORDER BY room_id")) {
            while (rs.next()) {
                Room r = new Room(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getDouble(5));
                r.setOccupancyStatus(parse(Occupancy.class, rs.getString(6)));
                r.setCleanlinessStatus(parse(Cleanliness.class, rs.getString(7)));
                rooms.add(r);
            }
        }

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT booking_id, room_id, guest_id, manager_id, check_in_date, "
                     + "check_out_date, booking_status, confirmation_code FROM booking ORDER BY booking_id")) {
            while (rs.next()) {
                Booking b = new Booking(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4),
                        LocalDate.parse(rs.getString(5)), LocalDate.parse(rs.getString(6)));
                b.setBookingStatus(parse(BookingStatus.class, rs.getString(7)));
                b.setConfirmationCode(rs.getString(8));
                bookings.add(b);
                byId.put(b.getBookingId(), b);
            }
        }

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT occupant_id, booking_id, full_name, age_or_id_ref "
                     + "FROM booking_occupant ORDER BY occupant_id")) {
            while (rs.next()) {
                Booking b = byId.get(rs.getInt(2));
                if (b != null) b.getOccupants().add(new Occupant(rs.getInt(1), rs.getInt(2),
                        rs.getString(3), rs.getString(4)));
            }
        }

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT payment_id, booking_id, amount, payment_method, "
                     + "payment_status, payment_date FROM payment ORDER BY payment_id")) {
            while (rs.next()) {
                Payment p = new Payment(rs.getInt(1), rs.getInt(2), rs.getDouble(3), rs.getString(4),
                        parse(PaymentStatus.class, rs.getString(5)),
                        Timestamp.valueOf(rs.getString(6)).toLocalDateTime());
                payments.add(p);
                Booking b = byId.get(p.getBookingId());
                if (b != null) b.setPayment(p);
            }
        }
    }

    private void seed() throws SQLException {
        insert("INSERT INTO hotel_manager (username, password_hash, full_name, email, role) VALUES (?, ?, ?, ?, ?)",
                "manager", sha256("hotel123"), "Hotel Manager", "manager@hotel.local", "Manager");
        insert("INSERT INTO hotel_manager (username, password_hash, full_name, email, role) VALUES (?, ?, ?, ?, ?)",
                "admin", sha256("admin123"), "System Admin", "admin@hotel.local", "Manager");

        for (int floor = 1; floor <= 3; floor++) {
            for (int n = 1; n <= 6; n++) {
                String type = n <= 3 ? "Standard" : (n <= 5 ? "Deluxe" : "Suite");
                double price = n <= 3 ? 1500 : (n <= 5 ? 2200 : 3500);
                insert("INSERT INTO room (room_number, room_type, floor_number, price_per_night) VALUES (?, ?, ?, ?)",
                        String.valueOf(floor * 100 + n), type, floor, price);
            }
        }
        load();

        User mgr = new User(1, "manager", "", "Hotel Manager", "Manager");
        LocalDate today = LocalDate.now();

        Booking b1 = createBooking(findByNumber("101"), "0917-111-2222",
                List.of("Juan Dela Cruz", "Maria Dela Cruz"), today, today.plusDays(2), mgr);
        recordPayment(b1, 4500, "GCash");
        updateBookingStatus(b1, BookingStatus.CHECKED_IN);

        Booking b2 = createBooking(findByNumber("103"), "0918-333-4444",
                List.of("Ana Reyes"), today.plusDays(1), today.plusDays(3), mgr);
        recordPayment(b2, 3200, "Credit Card");

        createBooking(findByNumber("205"), "0920-555-6666",
                List.of("Pedro Santos"), today.plusDays(2), today.plusDays(4), mgr);

        updateRoomStatus(findByNumber("202"), Occupancy.UNOCCUPIED, Cleanliness.DIRTY);
        updateRoomStatus(findByNumber("206"), Occupancy.UNOCCUPIED, Cleanliness.DIRTY);
        updateRoomStatus(findByNumber("304"), Occupancy.UNOCCUPIED, Cleanliness.DIRTY);
    }

    private Room findByNumber(String number) {
        for (Room r : rooms) if (r.getRoomNumber().equals(number)) return r;
        return null;
    }

    private void saveRoom(int roomId, Occupancy occupancy, Cleanliness cleanliness) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE room SET occupancy_status = ?, cleanliness_status = ? WHERE room_id = ?")) {
            ps.setString(1, occupancy.toString());
            ps.setString(2, cleanliness.toString());
            ps.setInt(3, roomId);
            ps.executeUpdate();
        }
    }

    private int insert(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    private void rollback() {
        try {
            conn.rollback();
        } catch (SQLException ignored) {
        }
    }

    private void restoreAutoCommit() {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {
        }
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String label) {
        for (E e : type.getEnumConstants()) {
            if (e.toString().equals(label)) return e;
        }
        throw new IllegalArgumentException("Unknown " + type.getSimpleName() + " value: " + label);
    }
}

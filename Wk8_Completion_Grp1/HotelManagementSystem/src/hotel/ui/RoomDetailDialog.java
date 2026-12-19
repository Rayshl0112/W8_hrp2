package hotel.ui;

import hotel.data.DataStore;
import hotel.data.DatabaseException;
import hotel.model.*;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class RoomDetailDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final Room room;
    private final User user;
    private final DataStore store = DataStore.get();

    private final JLabel bookingIdLabel = new JLabel();
    private final JLabel occupantsLabel = new JLabel();
    private final JLabel checkInLabel = new JLabel();
    private final JLabel checkOutLabel = new JLabel();
    private final JLabel bookingStatusLabel = new JLabel();
    private final JLabel confirmationLabel = new JLabel();
    private final JLabel paymentLabel = new JLabel();

    private final JComboBox<Occupancy> occupancyCombo = new JComboBox<>(Occupancy.values());
    private final JComboBox<Cleanliness> cleanlinessCombo = new JComboBox<>(Cleanliness.values());
    private final JComboBox<BookingStatus> bookingStatusCombo = new JComboBox<>(BookingStatus.values());

    private final JButton saveRoomButton = new JButton("Save Room Status");
    private final JButton assignButton = new JButton("Assign Guest");
    private final JButton paymentButton = new JButton("Record Payment");
    private final JButton applyStatusButton = new JButton("Apply Booking Status");

    public RoomDetailDialog(Frame owner, Room room, User user) {
        super(owner, "Room " + room.getRoomNumber(), true);
        this.room = room;
        this.user = user;

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JLabel title = new JLabel("Room " + room.getRoomNumber() + "  -  " + room.getRoomType()
                + ", Floor " + room.getFloorNumber());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(title);
        root.add(Box.createVerticalStrut(8));

        root.add(section("Booking Details", buildDetailsPanel()));
        root.add(Box.createVerticalStrut(8));
        root.add(section("Room Status", buildRoomStatusPanel()));
        root.add(Box.createVerticalStrut(8));
        root.add(section("Booking Actions", buildActionsPanel()));
        root.add(Box.createVerticalStrut(8));

        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel closePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        closePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        closePanel.add(close);
        root.add(closePanel);

        setContentPane(root);
        registerListeners();
        load();

        setLocationRelativeTo(owner);
    }

    private JPanel section(String title, JPanel content) {
        content.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(4, 8, 6, 8)));
        content.setAlignmentX(Component.LEFT_ALIGNMENT);
        return content;
    }

    private JPanel buildDetailsPanel() {
        JPanel p = new JPanel(new GridLayout(0, 2, 6, 4));
        addRow(p, "Booking ID:", bookingIdLabel);
        addRow(p, "Occupant Name(s):", occupantsLabel);
        addRow(p, "Check-in Date:", checkInLabel);
        addRow(p, "Check-out Date:", checkOutLabel);
        addRow(p, "Booking Status:", bookingStatusLabel);
        addRow(p, "Confirmation Code:", confirmationLabel);
        addRow(p, "Payment:", paymentLabel);
        return p;
    }

    private void addRow(JPanel p, String label, JLabel value) {
        JLabel l = new JLabel(label);
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        p.add(l);
        p.add(value);
    }

    private JPanel buildRoomStatusPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        p.add(new JLabel("Occupancy:"));
        p.add(occupancyCombo);
        p.add(new JLabel("Cleanliness:"));
        p.add(cleanlinessCombo);
        p.add(saveRoomButton);
        return p;
    }

    private JPanel buildActionsPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        p.add(assignButton);
        p.add(paymentButton);
        p.add(bookingStatusCombo);
        p.add(applyStatusButton);
        return p;
    }

    private void registerListeners() {
        saveRoomButton.addActionListener(e -> guarded(this::saveRoomStatus));
        assignButton.addActionListener(e -> guarded(this::assignGuest));
        paymentButton.addActionListener(e -> guarded(this::recordPayment));
        applyStatusButton.addActionListener(e -> guarded(this::applyBookingStatus));
    }

    private void guarded(Runnable action) {
        try {
            action.run();
        } catch (DatabaseException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
            load();
        }
    }

    private void load() {
        Booking b = store.getActiveBooking(room.getRoomId());

        if (b == null) {
            bookingIdLabel.setText("-");
            occupantsLabel.setText("-");
            checkInLabel.setText("-");
            checkOutLabel.setText("-");
            bookingStatusLabel.setText("No active booking");
            confirmationLabel.setText("-");
            paymentLabel.setText("-");
        } else {
            bookingIdLabel.setText(String.valueOf(b.getBookingId()));
            StringBuilder sb = new StringBuilder("<html>");
            for (Occupant o : b.getOccupants()) sb.append(o.getFullName()).append("<br>");
            occupantsLabel.setText(sb.append("</html>").toString());
            checkInLabel.setText(String.valueOf(b.getCheckInDate()));
            checkOutLabel.setText(String.valueOf(b.getCheckOutDate()));
            bookingStatusLabel.setText(b.getBookingStatus().toString());
            confirmationLabel.setText(b.getConfirmationCode() == null ? "(not yet confirmed)" : b.getConfirmationCode());
            Payment p = b.getPayment();
            paymentLabel.setText(p == null ? "No payment yet"
                    : String.format("PHP %,.2f via %s (%s)", p.getAmountPaid(), p.getPaymentMethod(), p.getPaymentStatus()));
            bookingStatusCombo.setSelectedItem(b.getBookingStatus());
        }

        occupancyCombo.setSelectedItem(room.getOccupancyStatus());
        cleanlinessCombo.setSelectedItem(room.getCleanlinessStatus());

        assignButton.setEnabled(b == null);
        paymentButton.setEnabled(b != null && b.getPayment() == null);
        bookingStatusCombo.setEnabled(b != null);
        applyStatusButton.setEnabled(b != null);
        pack();
    }

    private void saveRoomStatus() {
        Occupancy newOcc = (Occupancy) occupancyCombo.getSelectedItem();
        Cleanliness newClean = (Cleanliness) cleanlinessCombo.getSelectedItem();
        Booking active = store.getActiveBooking(room.getRoomId());

        if (newOcc == Occupancy.UNOCCUPIED && active != null) {
            JOptionPane.showMessageDialog(this,
                    "This room still has an active booking (ID " + active.getBookingId() + ").\n"
                            + "Complete or cancel the booking first.",
                    "Cannot Mark Unoccupied", JOptionPane.WARNING_MESSAGE);
            load();
            return;
        }
        store.updateRoomStatus(room, newOcc, newClean);
        JOptionPane.showMessageDialog(this, "Room status updated.", "Saved", JOptionPane.INFORMATION_MESSAGE);
        load();
    }

    private void assignGuest() {
        if (room.getOccupancyStatus() == Occupancy.OCCUPIED) {
            JOptionPane.showMessageDialog(this,
                    "Room " + room.getRoomNumber() + " is already Occupied.\nDouble-booking is not allowed.",
                    "Double-Booking Blocked", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (room.getCleanlinessStatus() == Cleanliness.DIRTY) {
            int c = JOptionPane.showConfirmDialog(this,
                    "Room " + room.getRoomNumber() + " is marked DIRTY.\nAssign a guest anyway?",
                    "Cleanliness Warning", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (c != JOptionPane.YES_OPTION) return;
        }

        JTextField names = new JTextField(20);
        JTextField contact = new JTextField(20);
        JTextField checkIn = new JTextField(LocalDate.now().toString());
        JTextField checkOut = new JTextField(LocalDate.now().plusDays(1).toString());
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Guest name(s), comma-separated:")); form.add(names);
        form.add(new JLabel("Contact number:"));                 form.add(contact);
        form.add(new JLabel("Check-in (yyyy-mm-dd):"));          form.add(checkIn);
        form.add(new JLabel("Check-out (yyyy-mm-dd):"));         form.add(checkOut);

        int result = JOptionPane.showConfirmDialog(this, form, "Assign Guest to Room " + room.getRoomNumber(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        try {
            List<String> guests = new ArrayList<>();
            for (String n : names.getText().split(",")) {
                if (!n.trim().isEmpty()) guests.add(n.trim());
            }
            if (guests.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter at least one guest name.",
                        "Missing Info", JOptionPane.WARNING_MESSAGE);
                return;
            }
            LocalDate in = LocalDate.parse(checkIn.getText().trim());
            LocalDate out = LocalDate.parse(checkOut.getText().trim());
            if (!out.isAfter(in)) {
                JOptionPane.showMessageDialog(this, "Check-out must be after check-in.",
                        "Invalid Dates", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Booking b = store.createBooking(room, contact.getText().trim(), guests, in, out, user);
            JOptionPane.showMessageDialog(this,
                    "Booking #" + b.getBookingId() + " created (Pending).\nRecord payment to confirm it.",
                    "Booking Created", JOptionPane.INFORMATION_MESSAGE);
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Use the date format yyyy-mm-dd (e.g. 2026-12-20).",
                    "Invalid Date", JOptionPane.ERROR_MESSAGE);
        } catch (IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Booking Blocked", JOptionPane.ERROR_MESSAGE);
        }
        load();
    }

    private void recordPayment() {
        Booking b = store.getActiveBooking(room.getRoomId());
        if (b == null) return;

        long nights = Math.max(1, ChronoUnit.DAYS.between(b.getCheckInDate(), b.getCheckOutDate()));
        JTextField amount = new JTextField(String.format("%.2f", nights * room.getPricePerNight()));
        JComboBox<String> method = new JComboBox<>(new String[]{"Cash", "GCash", "Credit Card", "Bank Transfer"});
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Amount (PHP):")); form.add(amount);
        form.add(new JLabel("Payment method:")); form.add(method);

        int result = JOptionPane.showConfirmDialog(this, form, "Payment for Booking #" + b.getBookingId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        try {
            double value = Double.parseDouble(amount.getText().trim().replace(",", ""));
            if (value <= 0) throw new NumberFormatException();
            store.recordPayment(b, value, (String) method.getSelectedItem());
            JOptionPane.showMessageDialog(this,
                    "Payment verified. Booking is now Confirmed.\nConfirmation code: " + b.getConfirmationCode(),
                    "Booking Confirmed", JOptionPane.INFORMATION_MESSAGE);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Enter a valid amount greater than 0.",
                    "Invalid Amount", JOptionPane.ERROR_MESSAGE);
        }
        load();
    }

    private void applyBookingStatus() {
        Booking b = store.getActiveBooking(room.getRoomId());
        if (b == null) return;
        BookingStatus target = (BookingStatus) bookingStatusCombo.getSelectedItem();
        if (target == b.getBookingStatus()) return;

        boolean needsPayment = target == BookingStatus.CONFIRMED || target == BookingStatus.CHECKED_IN
                || target == BookingStatus.COMPLETED;
        if (needsPayment && b.getPayment() == null) {
            JOptionPane.showMessageDialog(this, "Record the payment first before setting this status.",
                    "Payment Required", JOptionPane.WARNING_MESSAGE);
            load();
            return;
        }
        if (target == BookingStatus.COMPLETED || target == BookingStatus.CANCELLED) {
            int c = JOptionPane.showConfirmDialog(this,
                    "Mark booking #" + b.getBookingId() + " as " + target + "?\nThe room will become Unoccupied"
                            + (target == BookingStatus.COMPLETED ? " and Dirty." : "."),
                    "Confirm", JOptionPane.YES_NO_OPTION);
            if (c != JOptionPane.YES_OPTION) { load(); return; }
        }
        store.updateBookingStatus(b, target);
        load();
    }
}
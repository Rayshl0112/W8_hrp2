package hotel.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Booking {
    private final int bookingId;
    private final int roomId;
    private final int guestId;
    private final int updatedBy;
    private String confirmationCode;
    private final LocalDate checkInDate;
    private final LocalDate checkOutDate;
    private BookingStatus bookingStatus = BookingStatus.PENDING;
    private final List<Occupant> occupants = new ArrayList<>();
    private Payment payment;

    public Booking(int bookingId, int roomId, int guestId, int updatedBy, LocalDate checkInDate, LocalDate checkOutDate) {
        this.bookingId = bookingId;
        this.roomId = roomId;
        this.guestId = guestId;
        this.updatedBy = updatedBy;
        this.checkInDate = checkInDate;
        this.checkOutDate = checkOutDate;
    }

    public boolean isActive() {
        return bookingStatus == BookingStatus.PENDING
                || bookingStatus == BookingStatus.CONFIRMED
                || bookingStatus == BookingStatus.CHECKED_IN;
    }

    public int getBookingId() { return bookingId; }
    public int getRoomId() { return roomId; }
    public int getGuestId() { return guestId; }
    public int getUpdatedBy() { return updatedBy; }
    public String getConfirmationCode() { return confirmationCode; }
    public void setConfirmationCode(String c) { this.confirmationCode = c; }
    public LocalDate getCheckInDate() { return checkInDate; }
    public LocalDate getCheckOutDate() { return checkOutDate; }
    public BookingStatus getBookingStatus() { return bookingStatus; }
    public void setBookingStatus(BookingStatus s) { this.bookingStatus = s; }
    public List<Occupant> getOccupants() { return occupants; }
    public Payment getPayment() { return payment; }
    public void setPayment(Payment p) { this.payment = p; }
}
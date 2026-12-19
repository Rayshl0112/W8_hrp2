package hotel.model;

public enum BookingStatus {
    PENDING("Pending"), CONFIRMED("Confirmed"), CHECKED_IN("Checked-In"),
    COMPLETED("Completed"), CANCELLED("Cancelled");

    private final String label;
    BookingStatus(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
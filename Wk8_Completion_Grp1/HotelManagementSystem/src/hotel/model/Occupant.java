package hotel.model;

public class Occupant {
    private final int occupantId;
    private final int bookingId;
    private final String fullName;
    private final String ageOrIdRef;

    public Occupant(int occupantId, int bookingId, String fullName, String ageOrIdRef) {
        this.occupantId = occupantId;
        this.bookingId = bookingId;
        this.fullName = fullName;
        this.ageOrIdRef = ageOrIdRef;
    }

    public int getOccupantId() { return occupantId; }
    public int getBookingId() { return bookingId; }
    public String getFullName() { return fullName; }
    public String getAgeOrIdRef() { return ageOrIdRef; }
}

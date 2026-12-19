package hotel.model;

public class Room {
    private final int roomId;
    private final String roomNumber;
    private final String roomType;
    private final int floorNumber;
    private final double pricePerNight;
    private Occupancy occupancyStatus = Occupancy.UNOCCUPIED;
    private Cleanliness cleanlinessStatus = Cleanliness.CLEAN;

    public Room(int roomId, String roomNumber, String roomType, int floorNumber, double pricePerNight) {
        this.roomId = roomId;
        this.roomNumber = roomNumber;
        this.roomType = roomType;
        this.floorNumber = floorNumber;
        this.pricePerNight = pricePerNight;
    }

    public int getRoomId() { return roomId; }
    public String getRoomNumber() { return roomNumber; }
    public String getRoomType() { return roomType; }
    public int getFloorNumber() { return floorNumber; }
    public double getPricePerNight() { return pricePerNight; }
    public Occupancy getOccupancyStatus() { return occupancyStatus; }
    public void setOccupancyStatus(Occupancy o) { this.occupancyStatus = o; }
    public Cleanliness getCleanlinessStatus() { return cleanlinessStatus; }
    public void setCleanlinessStatus(Cleanliness c) { this.cleanlinessStatus = c; }
}

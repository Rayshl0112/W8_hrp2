package hotel.model;

public enum Occupancy {
    OCCUPIED("Occupied"), UNOCCUPIED("Unoccupied");

    private final String label;
    Occupancy(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
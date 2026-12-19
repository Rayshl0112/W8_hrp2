package hotel.model;

public enum Cleanliness {
    CLEAN("Clean"), DIRTY("Dirty");

    private final String label;
    Cleanliness(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
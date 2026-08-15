package controller.unit;

public record BuildingAvailability(boolean available, String message) {
    public BuildingAvailability {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }

    public static BuildingAvailability available(String message) {
        return new BuildingAvailability(true, message);
    }

    public static BuildingAvailability unavailable(String message) {
        return new BuildingAvailability(false, message);
    }
}

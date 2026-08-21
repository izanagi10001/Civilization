package controller.tribe;

public record TribeActionAvailability(boolean available, String message) {
    public TribeActionAvailability {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }

    public static TribeActionAvailability available(String message) {
        return new TribeActionAvailability(true, message);
    }

    public static TribeActionAvailability unavailable(String message) {
        return new TribeActionAvailability(false, message);
    }
}

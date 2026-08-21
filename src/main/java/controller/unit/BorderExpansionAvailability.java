package controller.unit;

public record BorderExpansionAvailability(boolean available, String message) {
    public BorderExpansionAvailability {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }

    public static BorderExpansionAvailability available(String message) {
        return new BorderExpansionAvailability(true, message);
    }

    public static BorderExpansionAvailability unavailable(String message) {
        return new BorderExpansionAvailability(false, message);
    }
}

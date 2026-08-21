package controller.infrastructure;

public record InfrastructureAvailability(boolean available, String message) {
    public InfrastructureAvailability {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }

    public static InfrastructureAvailability available(String message) {
        return new InfrastructureAvailability(true, message);
    }

    public static InfrastructureAvailability unavailable(String message) {
        return new InfrastructureAvailability(false, message);
    }
}

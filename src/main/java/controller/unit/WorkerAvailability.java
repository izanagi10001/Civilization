package controller.unit;

public record WorkerAvailability(boolean available, String message) {
    public WorkerAvailability {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }

    public static WorkerAvailability available(String message) {
        return new WorkerAvailability(true, message);
    }

    public static WorkerAvailability unavailable(String message) {
        return new WorkerAvailability(false, message);
    }
}

package controller.movement;

public record MovementAvailability(boolean available, int actionPointCost, String message) {
    public MovementAvailability {
        if (actionPointCost < 0 || message == null || message.isBlank()) {
            throw new IllegalArgumentException("Invalid movement availability");
        }
    }

    public static MovementAvailability available(int actionPointCost, String message) {
        return new MovementAvailability(true, actionPointCost, message);
    }

    public static MovementAvailability unavailable(String message) {
        return new MovementAvailability(false, 0, message);
    }
}

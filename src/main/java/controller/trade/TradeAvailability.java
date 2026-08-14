package controller.trade;

public record TradeAvailability(boolean available, String message) {
    public TradeAvailability {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }

    public static TradeAvailability available(String message) {
        return new TradeAvailability(true, message);
    }

    public static TradeAvailability unavailable(String message) {
        return new TradeAvailability(false, message);
    }
}

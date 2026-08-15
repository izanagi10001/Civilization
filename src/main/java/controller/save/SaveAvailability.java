package controller.save;

public record SaveAvailability(boolean available, String reason) {
    public SaveAvailability {
        reason = reason == null ? "" : reason;
        if (!available && reason.isBlank()) throw new IllegalArgumentException("reason");
    }

    public static SaveAvailability allowed() {
        return new SaveAvailability(true, "");
    }

    public static SaveAvailability blocked(String reason) {
        return new SaveAvailability(false, reason);
    }
}

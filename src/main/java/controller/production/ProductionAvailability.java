package controller.production;

import java.util.Objects;

public record ProductionAvailability(boolean available, String reason) {
    public ProductionAvailability {
        Objects.requireNonNull(reason, "reason");
        if (available && !reason.isEmpty()) throw new IllegalArgumentException("reason");
        if (!available && reason.isBlank()) throw new IllegalArgumentException("reason");
    }

    public static ProductionAvailability allowed() {
        return new ProductionAvailability(true, "");
    }

    public static ProductionAvailability denied(String reason) {
        return new ProductionAvailability(false, reason);
    }
}

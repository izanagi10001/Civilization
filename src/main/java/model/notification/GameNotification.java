package model.notification;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record GameNotification(int turn, NotificationType type, String message) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public GameNotification {
        if (turn <= 0) throw new IllegalArgumentException("turn");
        Objects.requireNonNull(type, "type");
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message");
    }
}

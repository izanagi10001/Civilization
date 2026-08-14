package model.notification;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public final class NotificationCenter implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final int MAX_NOTIFICATIONS = 100;
    private final List<GameNotification> notifications = new ArrayList<>();

    public void publish(GameNotification notification) {
        if (notification == null) return;
        notifications.add(notification);
        if (notifications.size() > MAX_NOTIFICATIONS) notifications.remove(0);
    }

    public List<GameNotification> getNotifications() {
        return List.copyOf(notifications);
    }

    public List<GameNotification> getNotificationsForTurn(int turn) {
        return notifications.stream().filter(notification -> notification.turn() == turn).toList();
    }
}

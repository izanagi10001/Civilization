package view.event;

import model.notification.GameNotification;
import model.notification.NotificationType;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class WildlifeNotificationUiTest {
    @Test
    void longBattleReportWrapsWithoutLosingDiceOrOutcome() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String message = "Bear attack at (12, 18). Bear die: 6; defender dice: [6, 3] "
                    + "(wall bonus +2, capped at 6). Highest dice compared; ties favor the defender. "
                    + "Defense won: bear defeated, defenders unharmed.";
            JPanel card = NotificationHistoryDialog.eventCard(
                    new GameNotification(9, NotificationType.WILDLIFE_COMBAT, message));
            JTextArea text = Stream.of(card.getComponents()).filter(JTextArea.class::isInstance)
                    .map(JTextArea.class::cast).findFirst().orElseThrow();
            assertEquals(message, text.getText());
            assertTrue(text.getLineWrap());
            assertFalse(text.isEditable());
            card.setSize(600, card.getPreferredSize().height);
            card.doLayout();
            assertTrue(text.getHeight() >= text.getPreferredSize().height);
            assertTrue(card.getMaximumSize().height >= card.getPreferredSize().height);
        });
    }
}

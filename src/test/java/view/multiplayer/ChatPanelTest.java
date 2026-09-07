package view.multiplayer;

import client.chat.ChatMessageView;
import client.network.SendReceipt;
import client.network.SendStatus;
import org.junit.jupiter.api.Test;
import protocol.message.MessageId;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatPanelTest {
    @Test
    void immutableServerChatHistoryRendersOnTheEdt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ChatPanel panel = new ChatPanel(text -> new SendReceipt(
                    MessageId.create(), SendStatus.QUEUED, 1, "queued"));
            panel.render(List.of(
                    new ChatMessageView("m1", Instant.parse("2026-09-06T12:00:00Z"),
                            "lobby:1", "p1", "Alice", "Hello"),
                    new ChatMessageView("m2", Instant.parse("2026-09-06T12:00:01Z"),
                            "lobby:1", "p2", "Bob", "Hi")
            ));

            assertEquals(2, panel.displayedMessageCount());
        });
    }
}

package client.controller;

import client.network.SendReceipt;
import client.network.SendStatus;
import org.junit.jupiter.api.Test;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyJoinRequest;
import protocol.message.LobbyLeaveRequest;
import protocol.message.LobbyMapSelectionRequest;
import protocol.message.LobbyReadyRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyControllerTest {
    @Test
    void everyUiCommandBecomesAQueuedTypedRequestWithoutSocketAccess() {
        List<MessageEnvelope<? extends ProtocolMessage>> sent = new ArrayList<>();
        LobbyController controller = new LobbyController(message -> {
            sent.add(message);
            return new SendReceipt(message.messageId(), SendStatus.QUEUED, sent.size(), "queued");
        });

        assertTrue(controller.create("Artemis").accepted());
        assertTrue(controller.join("lobby-1", "Apollo").accepted());
        assertTrue(controller.setReady("lobby-1", true).accepted());
        assertTrue(controller.selectMap("lobby-1", "BALANCED_PANGAEA").accepted());
        assertTrue(controller.start("lobby-1").accepted());
        assertTrue(controller.leave("lobby-1").accepted());

        assertEquals(List.of(LobbyCreateRequest.class, LobbyJoinRequest.class, LobbyReadyRequest.class,
                        LobbyMapSelectionRequest.class, LobbyStartRequest.class, LobbyLeaveRequest.class),
                sent.stream().map(message -> message.payload().getClass()).toList());
        assertTrue(((LobbyReadyRequest) sent.get(2).payload()).ready());
        assertEquals("BALANCED_PANGAEA", ((LobbyMapSelectionRequest) sent.get(3).payload()).mapId());
    }
}

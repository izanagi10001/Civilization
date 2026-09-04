package client.controller;

import client.network.SendReceipt;
import client.network.SendStatus;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.ProtocolMessage;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemoteActionControllerTest {
    @Test
    void controllerBuildsARequestAndDelegatesWithoutKnowingTheSocket() {
        AtomicReference<MessageEnvelope<? extends ProtocolMessage>> captured = new AtomicReference<>();
        MessageFactory messages = new MessageFactory(
                Clock.fixed(Instant.parse("2026-09-04T12:00:00Z"), ZoneOffset.UTC),
                () -> UUID.fromString("7e9624bb-ce6a-4bed-8284-630632b80d48"));
        RemoteActionController controller = new RemoteActionController(message -> {
            captured.set(message);
            return new SendReceipt(message.messageId(), SendStatus.QUEUED, 1, "queued");
        }, messages);

        SendReceipt receipt = controller.submit("BUILD_FARM", Map.of("builderId", "b1", "hex", "4,8"));

        assertTrue(receipt.accepted());
        ActionRequest request = (ActionRequest) captured.get().payload();
        assertEquals("BUILD_FARM", request.action());
        assertEquals(Map.of("builderId", "b1", "hex", "4,8"), request.arguments());
        assertEquals("7e9624bb-ce6a-4bed-8284-630632b80d48", captured.get().messageId().toString());
    }
}

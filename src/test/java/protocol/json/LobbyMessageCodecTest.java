package protocol.json;

import org.junit.jupiter.api.Test;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyPlayerView;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.MessageType;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LobbyMessageCodecTest {
    private static final Instant NOW = Instant.parse("2026-09-04T12:00:00Z");
    private final MessageCodec codec = new MessageCodec();

    @Test
    void lobbyRequestsResponsesAndSnapshotsRoundTripWithoutDomainObjects() throws Exception {
        MessageFactory messages = factory(
                "90000000-0000-0000-0000-000000000001",
                "90000000-0000-0000-0000-000000000002",
                "90000000-0000-0000-0000-000000000003");
        MessageEnvelope<LobbyCreateRequest> request = messages.lobbyCreateRequest(
                new LobbyCreateRequest("Artemis"));
        MessageEnvelope<LobbyCommandResponse> response = messages.lobbyCommandResponse(request,
                new LobbyCommandResponse("10000000-0000-0000-0000-000000000001",
                        "CREATE_LOBBY", "LOBBY_CREATED", 1, Map.of("playerCount", "1")));
        LobbyStateBroadcast state = new LobbyStateBroadcast(
                "10000000-0000-0000-0000-000000000001",
                1,
                "WAITING",
                NOW,
                "20000000-0000-0000-0000-000000000001",
                "",
                List.of(new LobbyPlayerView("20000000-0000-0000-0000-000000000001",
                        "Artemis", NOW, false, true)));
        MessageEnvelope<LobbyStateBroadcast> broadcast = messages.lobbyState(request, state);

        assertEquals(request, codec.decode(codec.encode(request), LobbyCreateRequest.class));
        assertEquals(response, codec.decode(codec.encode(response), LobbyCommandResponse.class));
        assertEquals(broadcast, codec.decode(codec.encode(broadcast), LobbyStateBroadcast.class));
        assertEquals(MessageType.LOBBY_STATE_BROADCAST, broadcast.type());
        assertEquals(request.messageId(), response.correlation().orElseThrow());
        assertEquals(request.messageId(), broadcast.correlation().orElseThrow());
        assertFalse(codec.encode(broadcast).contains("model.entity.OwnerId"));
    }

    @Test
    void lobbySnapshotRejectsDuplicatePlayersAndAnInconsistentHost() {
        LobbyPlayerView host = new LobbyPlayerView(
                "20000000-0000-0000-0000-000000000001", "Artemis", NOW, true, true);
        LobbyPlayerView duplicate = new LobbyPlayerView(
                "20000000-0000-0000-0000-000000000001", "Apollo", NOW, true, false);

        assertThrows(IllegalArgumentException.class, () -> new LobbyStateBroadcast(
                "10000000-0000-0000-0000-000000000001", 1, "WAITING", NOW,
                host.playerId(), "BALANCED_PANGAEA", List.of(host, duplicate)));
        assertThrows(IllegalArgumentException.class, () -> new LobbyStateBroadcast(
                "10000000-0000-0000-0000-000000000001", 1, "WAITING", NOW,
                "20000000-0000-0000-0000-000000000002", "", List.of(host)));
    }

    private static MessageFactory factory(String... identifiers) {
        ArrayDeque<UUID> values = new ArrayDeque<>(List.of(identifiers).stream()
                .map(UUID::fromString).toList());
        return new MessageFactory(Clock.fixed(NOW, ZoneOffset.UTC), values::removeFirst);
    }
}

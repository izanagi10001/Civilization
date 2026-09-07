package server.lobby;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.message.ErrorResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyJoinRequest;
import protocol.message.LobbyMapSelectionRequest;
import protocol.message.LobbyReadyRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionCloseReason;
import server.network.ConnectionId;
import server.network.ConnectionInfo;
import server.network.ConnectionTermination;
import server.network.IdentityLifecycleListener;
import server.network.LobbyConnectionLifecycleListener;
import server.network.OutboundMessage;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-04T12:00:00Z");
    private static final String MAP = "BALANCED_PANGAEA";

    @Test
    void createAndJoinRespondToTheCallerAndBroadcastAuthoritativeState() {
        Fixture fixture = new Fixture();
        LobbyExecution created = fixture.service.create(fixture.hostConnection,
                fixture.messages.lobbyCreateRequest(new LobbyCreateRequest("Host")));
        LobbyId lobbyId = created.snapshot().orElseThrow().id();

        assertTrue(created.accepted());
        assertEquals(2, fixture.outbound.size());
        assertEquals(fixture.hostConnection, fixture.outbound.get(0).recipient());
        LobbyCommandResponse createResponse = (LobbyCommandResponse) fixture.outbound.get(0).message().payload();
        assertEquals("LOBBY_CREATED", createResponse.resultCode());
        assertEquals(lobbyId.toString(), createResponse.lobbyId());
        assertEquals(fixture.host.toString(), createResponse.result().get("playerId"));
        assertEquals("2", createResponse.result().get("minimumPlayers"));
        assertEquals("4", createResponse.result().get("maximumPlayers"));
        assertEquals("BALANCED_PANGAEA,ISLAND_CHAINS,TWIN_CONTINENTS",
                createResponse.result().get("availableMapIds"));
        assertTrue(fixture.outbound.get(1).message().payload() instanceof LobbyStateBroadcast);

        fixture.outbound.clear();
        LobbyExecution joined = fixture.service.join(fixture.guestConnection,
                fixture.messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId.toString(), "Guest")));

        assertTrue(joined.accepted());
        assertEquals(3, fixture.outbound.size());
        assertEquals(fixture.guestConnection, fixture.outbound.get(0).recipient());
        assertEquals(Set.of(fixture.hostConnection, fixture.guestConnection),
                Set.of(fixture.outbound.get(1).recipient(), fixture.outbound.get(2).recipient()));
        LobbyStateBroadcast state = (LobbyStateBroadcast) fixture.outbound.get(2).message().payload();
        assertEquals(2, state.players().size());
        assertEquals(fixture.host.toString(), state.hostPlayerId());
    }

    @Test
    void authenticationAndHostAuthorityReturnExactCorrelatedErrors() {
        Fixture fixture = new Fixture();
        ConnectionId stranger = ConnectionId.create();
        MessageEnvelope<LobbyCreateRequest> unauthenticated = fixture.messages.lobbyCreateRequest(
                new LobbyCreateRequest("Unknown"));

        LobbyExecution rejected = fixture.service.create(stranger, unauthenticated);

        assertFalse(rejected.accepted());
        assertEquals(LobbyErrorCode.AUTHENTICATION_REQUIRED.name(), rejected.code());
        ErrorResponse authenticationError = (ErrorResponse) fixture.outbound.get(0).message().payload();
        assertTrue(authenticationError.retryable());
        assertEquals(unauthenticated.messageId(),
                fixture.outbound.get(0).message().correlation().orElseThrow());

        fixture.outbound.clear();
        LobbyId lobbyId = fixture.service.create(fixture.hostConnection,
                fixture.messages.lobbyCreateRequest(new LobbyCreateRequest("Host")))
                .snapshot().orElseThrow().id();
        fixture.service.join(fixture.guestConnection,
                fixture.messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId.toString(), "Guest")));
        fixture.outbound.clear();
        MessageEnvelope<LobbyMapSelectionRequest> forbidden = fixture.messages.lobbyMapSelectionRequest(
                new LobbyMapSelectionRequest(lobbyId.toString(), MAP));

        LobbyExecution hostOnly = fixture.service.selectMap(fixture.guestConnection, forbidden);

        assertFalse(hostOnly.accepted());
        assertEquals(LobbyErrorCode.HOST_ONLY.name(), hostOnly.code());
        assertEquals(2, fixture.directory.snapshot(lobbyId).orElseThrow().revision());
        assertEquals(forbidden.messageId(), fixture.outbound.get(0).message().correlation().orElseThrow());
    }

    @Test
    void disconnectRemovesWaitingMemberBeforeRevokingItsConnectionIdentity() {
        Fixture fixture = new Fixture();
        LobbyId lobbyId = fixture.service.create(fixture.hostConnection,
                fixture.messages.lobbyCreateRequest(new LobbyCreateRequest("Host")))
                .snapshot().orElseThrow().id();
        fixture.service.join(fixture.guestConnection,
                fixture.messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId.toString(), "Guest")));
        fixture.outbound.clear();
        IdentityLifecycleListener lifecycle = new IdentityLifecycleListener(fixture.identities,
                new LobbyConnectionLifecycleListener(fixture.service));

        lifecycle.onClientDisconnected(
                new ConnectionInfo(fixture.guestConnection, NOW, "loopback"),
                new ConnectionTermination(ConnectionCloseReason.REMOTE_CLOSED, "closed"));

        LobbySnapshot state = fixture.directory.snapshot(lobbyId).orElseThrow();
        assertEquals(1, state.members().size());
        assertEquals(fixture.host, state.hostPlayerId());
        assertTrue(fixture.identities.find(fixture.guestConnection).isEmpty());
        assertEquals(1, fixture.outbound.size());
        assertEquals(fixture.hostConnection, fixture.outbound.get(0).recipient());
        assertTrue(fixture.outbound.get(0).message().payload() instanceof LobbyStateBroadcast);
    }

    @Test
    void validHostStartIsBroadcastExactlyOnceToEveryConnectedMember() {
        Fixture fixture = new Fixture();
        LobbyId lobbyId = fixture.service.create(fixture.hostConnection,
                fixture.messages.lobbyCreateRequest(new LobbyCreateRequest("Host")))
                .snapshot().orElseThrow().id();
        fixture.service.join(fixture.guestConnection,
                fixture.messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId.toString(), "Guest")));
        fixture.service.selectMap(fixture.hostConnection,
                fixture.messages.lobbyMapSelectionRequest(
                        new LobbyMapSelectionRequest(lobbyId.toString(), MAP)));
        fixture.service.setReady(fixture.hostConnection,
                fixture.messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId.toString(), true)));
        fixture.service.setReady(fixture.guestConnection,
                fixture.messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId.toString(), true)));
        fixture.outbound.clear();

        LobbyExecution started = fixture.service.start(fixture.hostConnection,
                fixture.messages.lobbyStartRequest(new LobbyStartRequest(lobbyId.toString())));

        assertTrue(started.accepted());
        assertEquals(LobbyStatus.STARTED, started.snapshot().orElseThrow().status());
        assertEquals(3, fixture.outbound.size());
        LobbyCommandResponse response = (LobbyCommandResponse) fixture.outbound.get(0).message().payload();
        assertEquals("LOBBY_STARTED", response.resultCode());
        assertTrue(fixture.outbound.subList(1, 3).stream()
                .allMatch(message -> ((LobbyStateBroadcast) message.message().payload())
                        .status().equals(LobbyStatus.STARTED.name())));
        assertEquals(Set.of(fixture.hostConnection, fixture.guestConnection),
                Set.of(fixture.outbound.get(1).recipient(), fixture.outbound.get(2).recipient()));
    }

    private static final class Fixture {
        private final OwnerId host = OwnerId.create();
        private final OwnerId guest = OwnerId.create();
        private final ConnectionId hostConnection = ConnectionId.create();
        private final ConnectionId guestConnection = ConnectionId.create();
        private final ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        private final LobbyDirectory directory = new LobbyDirectory(
                new LobbyConfiguration(2, 4, Set.of(MAP, "TWIN_CONTINENTS", "ISLAND_CHAINS")));
        private final List<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        private final MessageFactory messages = new MessageFactory();
        private final LobbyService service = new LobbyService(directory, identities, sent -> {
            outbound.addAll(sent);
            return DispatchReport.complete(sent.size());
        }, messages);

        private Fixture() {
            identities.authenticate(hostConnection, host);
            identities.authenticate(guestConnection, guest);
        }
    }
}

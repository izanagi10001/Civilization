package server.action;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;
import server.concurrent.AuthoritativeMatchCoordinator;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.ConnectionInfo;
import server.network.OutboundMessage;
import server.network.ServerEventListener;
import server.network.ServerMessageHandler;
import server.network.TcpMessageDispatcher;
import server.network.TcpServer;
import server.network.TcpServerConfiguration;
import server.validation.ActionValidationCode;
import server.validation.ActiveTurnRule;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerActionMessageHandlerIntegrationTest {
    private static final int MAX_FRAME_BYTES = 16_384;
    private final MessageCodec codec = new MessageCodec();
    private final MessageFactory messages = new MessageFactory();

    @Test
    void tcpActionsUseTheAuthenticatedConnectionAndReturnCorrelatedDecisions() throws Exception {
        AtomicReference<ServerMessageHandler> handler = new AtomicReference<>();
        ConnectedClient connected = new ConnectedClient();
        try (TcpServer server = new TcpServer(configuration(), codec,
                (connection, message) -> handler.get().handle(connection, message), connected)) {
            server.start();
            try (Socket client = connect(server)) {
                assertTrue(connected.await());
                OwnerId player = OwnerId.create();
                TurnState state = new TurnState(player);
                ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
                identities.authenticate(connected.connectionId(), player);
                ServerActionDefinition<TurnState> endTurn = new ServerActionDefinition<>(
                        "END_TURN",
                        List.of(new ActiveTurnRule<>(current -> current.activePlayer)),
                        (current, action) -> {
                            current.completedTurns++;
                            return ActionMutationResult.changed("TURN_ENDED",
                                    Map.of("playerId", action.playerId().toString()));
                        });
                AuthoritativeMatchCoordinator<TurnState, OutboundMessage> coordinator =
                        new AuthoritativeMatchCoordinator<>(state, new TcpMessageDispatcher(server));
                ServerActionService<TurnState> service = new ServerActionService<>(identities,
                        new ServerActionRegistry<>(List.of(endTurn)), coordinator);
                handler.set(new ServerActionMessageHandler<>(service));
                MessageFrameWriter writer = new MessageFrameWriter(client.getOutputStream(), MAX_FRAME_BYTES);
                MessageFrameReader reader = new MessageFrameReader(client.getInputStream(), MAX_FRAME_BYTES);

                MessageEnvelope<ActionRequest> forged = messages.actionRequest(new ActionRequest(
                        "END_TURN", Map.of("playerId", OwnerId.create().toString())));
                writer.write(codec.encode(forged));
                MessageEnvelope<ErrorResponse> rejected = codec.decode(
                        reader.read().orElseThrow(), ErrorResponse.class);

                assertEquals(ActionValidationCode.FORGED_IDENTITY.name(), rejected.payload().code());
                assertEquals(forged.messageId(), rejected.correlation().orElseThrow());
                assertEquals(0, state.completedTurns);
                assertEquals(0, coordinator.currentRevision());

                MessageEnvelope<ActionRequest> valid = messages.actionRequest(
                        new ActionRequest("END_TURN", Map.of()));
                writer.write(codec.encode(valid));
                MessageEnvelope<ActionResponse> accepted = codec.decode(
                        reader.read().orElseThrow(), ActionResponse.class);

                assertEquals("TURN_ENDED", accepted.payload().resultCode());
                assertEquals(valid.messageId(), accepted.correlation().orElseThrow());
                assertEquals(player.toString(), accepted.payload().result().get("playerId"));
                assertEquals(1, state.completedTurns);
                assertEquals(1, coordinator.currentRevision());
            }
        }
    }

    private static TcpServerConfiguration configuration() {
        return new TcpServerConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                8,
                MAX_FRAME_BYTES,
                0,
                Duration.ofSeconds(2));
    }

    private static Socket connect(TcpServer server) throws Exception {
        Socket socket = new Socket();
        socket.connect(server.localAddress(), 2_000);
        socket.setSoTimeout(2_000);
        return socket;
    }

    private static final class ConnectedClient implements ServerEventListener {
        private final CountDownLatch connected = new CountDownLatch(1);
        private final AtomicReference<ConnectionId> connectionId = new AtomicReference<>();

        @Override
        public void onClientConnected(ConnectionInfo connection) {
            connectionId.set(connection.id());
            connected.countDown();
        }

        private boolean await() throws InterruptedException {
            return connected.await(2, TimeUnit.SECONDS);
        }

        private ConnectionId connectionId() {
            return connectionId.get();
        }
    }

    private static final class TurnState {
        private final OwnerId activePlayer;
        private int completedTurns;

        private TurnState(OwnerId activePlayer) {
            this.activePlayer = activePlayer;
        }
    }
}

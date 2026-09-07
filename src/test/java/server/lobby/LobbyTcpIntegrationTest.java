package server.lobby;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ErrorResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionInfo;
import server.network.ServerEventListener;
import server.network.ServerMessageHandler;
import server.network.ServerMessageRouter;
import server.network.TcpMessageDispatcher;
import server.network.TcpServer;
import server.network.TcpServerConfiguration;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyTcpIntegrationTest {
    private static final int MAX_FRAME_BYTES = 16_384;
    private final MessageCodec codec = new MessageCodec();
    private final MessageFactory messages = new MessageFactory();

    @Test
    void lobbyMessagesTravelThroughTheTcpRouterWithCorrelatedServerDecisions() throws Exception {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        AuthenticatedConnections connections = new AuthenticatedConnections(identities);
        AtomicReference<ServerMessageHandler> router = new AtomicReference<>();
        try (TcpServer server = new TcpServer(configuration(), codec,
                (connection, message) -> router.get().handle(connection, message), connections)) {
            LobbyDirectory directory = new LobbyDirectory(new LobbyConfiguration(2, 4,
                    Set.of("BALANCED_PANGAEA", "TWIN_CONTINENTS", "ISLAND_CHAINS")));
            LobbyService service = new LobbyService(directory, identities, new TcpMessageDispatcher(server));
            LobbyServerMessageHandler lobbyHandler = new LobbyServerMessageHandler(service);
            Map<protocol.message.MessageType, ServerMessageHandler> routes = lobbyHandler.handledTypes().stream()
                    .collect(Collectors.toUnmodifiableMap(type -> type, type -> lobbyHandler));
            router.set(new ServerMessageRouter(routes));
            server.start();

            try (Socket client = connect(server)) {
                assertTrue(connections.await());
                MessageFrameWriter writer = new MessageFrameWriter(client.getOutputStream(), MAX_FRAME_BYTES);
                MessageFrameReader reader = new MessageFrameReader(client.getInputStream(), MAX_FRAME_BYTES);
                MessageEnvelope<LobbyCreateRequest> create = messages.lobbyCreateRequest(
                        new LobbyCreateRequest("NetworkHost"));

                writer.write(codec.encode(create));
                MessageEnvelope<LobbyCommandResponse> response = codec.decode(
                        reader.read().orElseThrow(), LobbyCommandResponse.class);
                MessageEnvelope<LobbyStateBroadcast> state = codec.decode(
                        reader.read().orElseThrow(), LobbyStateBroadcast.class);

                assertEquals("LOBBY_CREATED", response.payload().resultCode());
                assertEquals(create.messageId(), response.correlation().orElseThrow());
                assertEquals(create.messageId(), state.correlation().orElseThrow());
                assertEquals(1, state.payload().players().size());
                assertTrue(state.payload().players().get(0).host());

                MessageEnvelope<LobbyStartRequest> start = messages.lobbyStartRequest(
                        new LobbyStartRequest(response.payload().lobbyId()));
                writer.write(codec.encode(start));
                MessageEnvelope<ErrorResponse> rejected = codec.decode(
                        reader.read().orElseThrow(), ErrorResponse.class);

                assertEquals(LobbyErrorCode.MAP_NOT_SELECTED.name(), rejected.payload().code());
                assertEquals(start.messageId(), rejected.correlation().orElseThrow());
                assertTrue(server.isRunning());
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

    private static final class AuthenticatedConnections implements ServerEventListener {
        private final ConnectionIdentityRegistry identities;
        private final CountDownLatch connected = new CountDownLatch(1);

        private AuthenticatedConnections(ConnectionIdentityRegistry identities) {
            this.identities = identities;
        }

        @Override
        public void onClientConnected(ConnectionInfo connection) {
            identities.authenticate(connection.id(), OwnerId.create());
            connected.countDown();
        }

        private boolean await() throws InterruptedException {
            return connected.await(2, TimeUnit.SECONDS);
        }
    }
}

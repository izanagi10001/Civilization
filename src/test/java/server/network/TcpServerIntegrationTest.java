package server.network;

import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.StateUpdateBroadcast;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;
import server.concurrent.DispatchReport;

import java.io.DataOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TcpServerIntegrationTest {
    private static final int MAX_FRAME_BYTES = 16_384;
    private final MessageCodec codec = new MessageCodec();

    @Test
    void serverProcessesMessagesInOrderOnADedicatedConnectionThread() throws Exception {
        TestEvents events = new TestEvents(1);
        List<String> actions = new CopyOnWriteArrayList<>();
        List<String> handlerThreads = new CopyOnWriteArrayList<>();
        MessageFactory messages = new MessageFactory();
        try (TcpServer server = server((connection, message) -> {
            ActionRequest request = (ActionRequest) message.payload();
            actions.add(request.action());
            handlerThreads.add(Thread.currentThread().getName());
            connection.send(messages.actionResponse(message,
                    new ActionResponse(request.action(), "ACCEPTED", Map.of())));
        }, events)) {
            server.start();
            try (Socket client = connect(server)) {
                MessageFrameWriter writer = new MessageFrameWriter(client.getOutputStream(), MAX_FRAME_BYTES);
                MessageFrameReader reader = new MessageFrameReader(client.getInputStream(), MAX_FRAME_BYTES);
                MessageEnvelope<ActionRequest> first = messages.actionRequest(
                        new ActionRequest("MOVE_UNIT", Map.of("unitId", "u1")));
                MessageEnvelope<ActionRequest> second = messages.actionRequest(
                        new ActionRequest("END_TURN", Map.of()));

                writer.write(codec.encode(first));
                writer.write(codec.encode(second));

                MessageEnvelope<ActionResponse> firstResponse = codec.decode(reader.read().orElseThrow(),
                        ActionResponse.class);
                MessageEnvelope<ActionResponse> secondResponse = codec.decode(reader.read().orElseThrow(),
                        ActionResponse.class);

                assertEquals(List.of("MOVE_UNIT", "END_TURN"), actions);
                assertEquals(first.messageId(), firstResponse.correlation().orElseThrow());
                assertEquals(second.messageId(), secondResponse.correlation().orElseThrow());
                assertEquals(2, handlerThreads.size());
                assertEquals(handlerThreads.get(0), handlerThreads.get(1));
                assertTrue(handlerThreads.get(0).startsWith("tcp-client-"));
                assertNotEquals(Thread.currentThread().getName(), handlerThreads.get(0));
                assertEquals(1, server.activeConnectionCount());
                assertTrue(events.connected.await(2, TimeUnit.SECONDS));
            }
            assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
            assertEquals(ConnectionCloseReason.REMOTE_CLOSED, events.terminations.get(0).reason());
        }
    }

    @Test
    void everyClientOwnsADifferentReaderThread() throws Exception {
        TestEvents events = new TestEvents(2);
        Map<ConnectionId, String> readerThreads = new ConcurrentHashMap<>();
        CountDownLatch handled = new CountDownLatch(2);
        MessageFactory messages = new MessageFactory();
        try (TcpServer server = server((connection, message) -> {
            readerThreads.put(connection.info().id(), Thread.currentThread().getName());
            handled.countDown();
        }, events)) {
            server.start();
            try (Socket first = connect(server); Socket second = connect(server)) {
                MessageEnvelope<ActionRequest> request = messages.actionRequest(
                        new ActionRequest("END_TURN", Map.of()));
                new MessageFrameWriter(first.getOutputStream(), MAX_FRAME_BYTES).write(codec.encode(request));
                new MessageFrameWriter(second.getOutputStream(), MAX_FRAME_BYTES).write(codec.encode(request));

                assertTrue(handled.await(2, TimeUnit.SECONDS));
                assertEquals(2, readerThreads.size());
                assertEquals(2, new HashSet<>(readerThreads.values()).size());
                assertTrue(readerThreads.values().stream().allMatch(name -> name.startsWith("tcp-client-")));
                assertEquals(2, server.activeConnectionCount());
            }
            assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
        }
    }

    @Test
    void malformedProtocolMessageClosesOnlyItsConnection() throws Exception {
        TestEvents events = new TestEvents(1);
        AtomicInteger handled = new AtomicInteger();
        try (TcpServer server = server((connection, message) -> handled.incrementAndGet(), events)) {
            server.start();
            try (Socket client = connect(server)) {
                new MessageFrameWriter(client.getOutputStream(), MAX_FRAME_BYTES).write("{invalid-json");
                assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
                assertEquals(-1, client.getInputStream().read());
            }

            assertEquals(0, handled.get());
            assertEquals(ConnectionCloseReason.PROTOCOL_ERROR, events.terminations.get(0).reason());
            assertTrue(server.isRunning());
            assertEquals(0, server.activeConnectionCount());
        }
    }

    @Test
    void oversizedFrameIsRejectedWithoutReadingItsPayload() throws Exception {
        TestEvents events = new TestEvents(1);
        try (TcpServer server = server((connection, message) -> {
        }, events)) {
            server.start();
            try (Socket client = connect(server)) {
                DataOutputStream output = new DataOutputStream(client.getOutputStream());
                output.writeInt(MAX_FRAME_BYTES + 1);
                output.flush();

                assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
                assertEquals(-1, client.getInputStream().read());
            }

            assertEquals(ConnectionCloseReason.FRAME_ERROR, events.terminations.get(0).reason());
            assertTrue(events.terminations.get(0).detail().startsWith("FRAME_TOO_LARGE"));
        }
    }

    @Test
    void handlerFailureClosesItsClientWithoutStoppingTheListener() throws Exception {
        TestEvents events = new TestEvents(1);
        MessageFactory messages = new MessageFactory();
        try (TcpServer server = server((connection, message) -> {
            throw new IllegalStateException("test handler failure");
        }, events)) {
            server.start();
            try (Socket client = connect(server)) {
                new MessageFrameWriter(client.getOutputStream(), MAX_FRAME_BYTES).write(codec.encode(
                        messages.actionRequest(new ActionRequest("MOVE_UNIT", Map.of("unitId", "u1")))));

                assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
                assertEquals(-1, client.getInputStream().read());
            }

            assertEquals(ConnectionCloseReason.HANDLER_ERROR, events.terminations.get(0).reason());
            assertTrue(server.isRunning());
            assertEquals(0, server.activeConnectionCount());
        }
    }

    @Test
    void shutdownClosesClientsAndIsIdempotent() throws Exception {
        TestEvents events = new TestEvents(1);
        TcpServer server = server((connection, message) -> {
            connection.send(new MessageFactory().stateUpdate(
                    new StateUpdateBroadcast(0, "CONNECTED", Map.of())));
        }, events);
        server.start();
        Socket client = connect(server);
        assertTrue(events.connected.await(2, TimeUnit.SECONDS));

        server.close();
        server.close();

        assertEquals(-1, client.getInputStream().read());
        client.close();
        assertFalse(server.isRunning());
        assertEquals(0, server.activeConnectionCount());
        assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
        assertEquals(ConnectionCloseReason.SERVER_SHUTDOWN, events.terminations.get(0).reason());
        assertEquals(1, events.stopped.get());
    }

    @Test
    void tcpDispatcherRoutesByConnectionAndReportsUnavailableRecipients() throws Exception {
        TestEvents events = new TestEvents(1);
        MessageFactory messages = new MessageFactory();
        try (TcpServer server = server((connection, message) -> {
        }, events)) {
            server.start();
            try (Socket client = connect(server)) {
                assertTrue(events.connected.await(2, TimeUnit.SECONDS));
                ConnectionId recipient = server.activeConnections().get(0).id();
                MessageEnvelope<StateUpdateBroadcast> update = messages.stateUpdate(
                        new StateUpdateBroadcast(7, "ACTION_APPLIED", Map.of("unitId", "u1")));
                TcpMessageDispatcher dispatcher = new TcpMessageDispatcher(server);

                DispatchReport delivered = dispatcher.dispatch(List.of(new OutboundMessage(recipient, update)));
                MessageEnvelope<StateUpdateBroadcast> received = codec.decode(
                        new MessageFrameReader(client.getInputStream(), MAX_FRAME_BYTES).read().orElseThrow(),
                        StateUpdateBroadcast.class);
                DispatchReport unavailable = dispatcher.dispatch(List.of(
                        new OutboundMessage(ConnectionId.create(), update)));

                assertTrue(delivered.successful());
                assertEquals(update, received);
                assertFalse(unavailable.successful());
                assertEquals(1, unavailable.attempted());
                assertEquals(0, unavailable.delivered());
                assertEquals(1, unavailable.failures().size());
            }
            assertTrue(events.disconnected.await(2, TimeUnit.SECONDS));
        }
    }

    private TcpServer server(ServerMessageHandler handler, TestEvents events) {
        TcpServerConfiguration configuration = new TcpServerConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                16,
                MAX_FRAME_BYTES,
                0,
                Duration.ofSeconds(2)
        );
        return new TcpServer(configuration, codec, handler, events);
    }

    private static Socket connect(TcpServer server) throws Exception {
        Socket socket = new Socket();
        socket.connect(server.localAddress(), 2_000);
        socket.setSoTimeout(2_000);
        return socket;
    }

    private static final class TestEvents implements ServerEventListener {
        private final CountDownLatch connected;
        private final CountDownLatch disconnected;
        private final List<ConnectionTermination> terminations = new CopyOnWriteArrayList<>();
        private final AtomicInteger stopped = new AtomicInteger();

        private TestEvents(int expectedConnections) {
            connected = new CountDownLatch(expectedConnections);
            disconnected = new CountDownLatch(expectedConnections);
        }

        @Override
        public void onClientConnected(ConnectionInfo connection) {
            connected.countDown();
        }

        @Override
        public void onClientDisconnected(ConnectionInfo connection, ConnectionTermination termination) {
            terminations.add(termination);
            disconnected.countDown();
        }

        @Override
        public void onServerStopped() {
            stopped.incrementAndGet();
        }
    }
}

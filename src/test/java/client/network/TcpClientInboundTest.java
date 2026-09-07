package client.network;

import client.controller.RemoteActionController;
import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;
import protocol.message.StateUpdateBroadcast;
import protocol.transport.MessageFrameWriter;
import server.network.ServerEventListener;
import server.network.TcpServer;
import server.network.TcpServerConfiguration;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TcpClientInboundTest {
    private static final int MAX_FRAME_BYTES = 16_384;
    private final MessageCodec codec = new MessageCodec();

    @Test
    void readerPublishesServerMessagesInOrderOnItsOwnThread() throws Exception {
        MessageFactory messages = new MessageFactory();
        List<MessageEnvelope<? extends ProtocolMessage>> receivedMessages = new CopyOnWriteArrayList<>();
        List<String> readerThreads = new CopyOnWriteArrayList<>();
        CountDownLatch received = new CountDownLatch(3);
        ClientInboundEventBus events = new ClientInboundEventBus();
        events.subscribe(message -> {
            receivedMessages.add(message);
            readerThreads.add(Thread.currentThread().getName());
            received.countDown();
        });
        TcpServerConfiguration serverConfiguration = new TcpServerConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                8, MAX_FRAME_BYTES, 0, Duration.ofSeconds(2));
        try (TcpServer server = new TcpServer(serverConfiguration, codec, (connection, request) -> {
            connection.send(messages.actionResponse(request,
                    new ActionResponse("END_TURN", "ACCEPTED", Map.of("turn", "2"))));
            connection.send(messages.stateUpdate(request,
                    new StateUpdateBroadcast(2, "TURN_ENDED", Map.of("activePlayer", "p2"))));
            connection.send(messages.error(request,
                    new ErrorResponse("NOTICE", "Turn completed", false, Map.of())));
        }, ServerEventListener.noop())) {
            server.start();
            TcpClient client = new TcpClient(new TcpClientConfiguration(
                    server.localAddress(), MAX_FRAME_BYTES, 8, 2_000), codec,
                    ClientNetworkEventListener.noop(), events);
            try {
                client.start();
                assertTrue(client.awaitConnected(Duration.ofSeconds(2)));

                SendReceipt receipt = new RemoteActionController(client).submit("END_TURN", Map.of());

                assertTrue(receipt.accepted());
                assertTrue(received.await(2, TimeUnit.SECONDS));
                assertEquals(List.of(MessageType.ACTION_RESPONSE, MessageType.STATE_UPDATE_BROADCAST,
                        MessageType.ERROR_RESPONSE), receivedMessages.stream().map(MessageEnvelope::type).toList());
                assertTrue(readerThreads.stream().allMatch("tcp-client-inbound"::equals));
                assertFalse(readerThreads.stream().anyMatch("tcp-client-outbound"::equals));
                assertEquals(ClientConnectionState.CONNECTED, client.state());
            } finally {
                client.close();
                assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
            }
        }
    }

    @Test
    void malformedJsonFailsOnlyTheClientReaderWithAnExactCategory() throws Exception {
        assertInboundFailure("{not-json", ClientFailureCode.DECODE_FAILED);
    }

    @Test
    void serverRequestIsRejectedAsAnUnexpectedInboundMessage() throws Exception {
        MessageEnvelope<ActionRequest> request = new MessageFactory().actionRequest(
                new ActionRequest("SERVER_COMMAND", Map.of()));
        assertInboundFailure(codec.encode(request), ClientFailureCode.UNEXPECTED_MESSAGE);
    }

    @Test
    void remoteEofTerminatesBothWorkersAndReportsTheClosure() throws Exception {
        RecordingNetworkEvents events = new RecordingNetworkEvents();
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread peer = new Thread(() -> acceptAndClose(server), "test-server-close");
            peer.start();
            TcpClient client = new TcpClient(new TcpClientConfiguration(
                    new InetSocketAddress(InetAddress.getLoopbackAddress(), server.getLocalPort()),
                    MAX_FRAME_BYTES, 4, 2_000), codec, events);

            client.start();

            assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
            peer.join(2_000);
            assertEquals(ClientConnectionState.FAILED, client.state());
            assertEquals(List.of(ClientFailureCode.REMOTE_CLOSED), events.failureCodes());
        }
    }

    private void assertInboundFailure(String payload, ClientFailureCode expected) throws Exception {
        RecordingNetworkEvents events = new RecordingNetworkEvents();
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread peer = new Thread(() -> writeFrame(server, payload), "test-server-writer");
            peer.start();
            TcpClient client = new TcpClient(new TcpClientConfiguration(
                    new InetSocketAddress(InetAddress.getLoopbackAddress(), server.getLocalPort()),
                    MAX_FRAME_BYTES, 4, 2_000), codec, events);

            client.start();

            assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
            peer.join(2_000);
            assertEquals(ClientConnectionState.FAILED, client.state());
            assertEquals(List.of(expected), events.failureCodes());
        }
    }

    private static void writeFrame(ServerSocket server, String payload) {
        try (Socket socket = server.accept()) {
            new MessageFrameWriter(socket.getOutputStream(), MAX_FRAME_BYTES).write(payload);
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }

    private static void acceptAndClose(ServerSocket server) {
        try (Socket ignored = server.accept()) {
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }

    private static final class RecordingNetworkEvents implements ClientNetworkEventListener {
        private final List<ClientNetworkFailure> failures = new CopyOnWriteArrayList<>();

        @Override
        public void onFailure(ClientNetworkFailure failure) {
            failures.add(failure);
        }

        private List<ClientFailureCode> failureCodes() {
            return failures.stream().map(ClientNetworkFailure::code).toList();
        }
    }
}

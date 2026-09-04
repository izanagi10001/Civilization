package client.network;

import client.controller.RemoteActionController;
import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ActionRequest;
import protocol.message.MessageFactory;
import protocol.message.MessageId;
import server.network.TcpServer;
import server.network.TcpServerConfiguration;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TcpClientOutboundTest {
    private static final int MAX_FRAME_BYTES = 16_384;

    @Test
    void controllerQueuesOnSwingEdtAndWriterPreservesOrderOffTheEdt() throws Exception {
        List<String> receivedActions = new CopyOnWriteArrayList<>();
        CountDownLatch received = new CountDownLatch(2);
        TcpServerConfiguration serverConfiguration = new TcpServerConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                16, MAX_FRAME_BYTES, 0, Duration.ofSeconds(2));
        try (TcpServer server = new TcpServer(serverConfiguration, (connection, message) -> {
            receivedActions.add(((ActionRequest) message.payload()).action());
            received.countDown();
        })) {
            server.start();
            RecordingListener listener = new RecordingListener(2);
            TcpClientConfiguration clientConfiguration = new TcpClientConfiguration(
                    server.localAddress(), MAX_FRAME_BYTES, 16, 2_000);
            TcpClient client = new TcpClient(clientConfiguration, new MessageCodec(), listener);
            try {
                client.start();
                assertTrue(client.awaitConnected(Duration.ofSeconds(2)));
                RemoteActionController controller = new RemoteActionController(client);
                List<SendReceipt> receipts = new java.util.ArrayList<>();

                SwingUtilities.invokeAndWait(() -> {
                    receipts.add(controller.submit("MOVE_UNIT", Map.of("unitId", "u1", "target", "2,3")));
                    receipts.add(controller.submit("END_TURN", Map.of()));
                });

                assertTrue(receipts.stream().allMatch(SendReceipt::accepted));
                assertTrue(listener.sent.await(2, TimeUnit.SECONDS));
                assertTrue(received.await(2, TimeUnit.SECONDS));
                assertEquals(List.of("MOVE_UNIT", "END_TURN"), receivedActions);
                assertEquals(2, listener.senderThreads.size());
                assertTrue(listener.senderThreads.stream().allMatch("tcp-client-outbound"::equals));
                assertFalse(listener.senderThreads.stream().anyMatch(name -> name.startsWith("AWT-EventQueue")));
                assertEquals(ClientConnectionState.CONNECTED, client.state());
            } finally {
                client.close();
                assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
                assertEquals(ClientConnectionState.CLOSED, client.state());
            }
        }
    }

    @Test
    void sendStatusExplainsNotStartedAndClosedStates() throws Exception {
        TcpClient client = new TcpClient(TcpClientConfiguration.defaults("127.0.0.1", 9));
        RemoteActionController controller = new RemoteActionController(client);

        SendReceipt beforeStart = controller.submit("END_TURN", Map.of());
        client.close();
        SendReceipt afterClose = controller.submit("END_TURN", Map.of());

        assertEquals(SendStatus.NOT_STARTED, beforeStart.status());
        assertEquals(SendStatus.CLOSED, afterClose.status());
        assertFalse(beforeStart.accepted());
        assertTrue(client.awaitTermination(Duration.ofSeconds(1)));
        assertThrows(IllegalStateException.class, client::start);
    }

    @Test
    void boundedQueueRejectsOverflowWithoutBlockingTheCaller() throws Exception {
        BlockingConnectSocket socket = new BlockingConnectSocket();
        TcpClientConfiguration configuration = new TcpClientConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 9),
                MAX_FRAME_BYTES, 1, 2_000);
        TcpClient client = new TcpClient(configuration, new MessageCodec(),
                ClientNetworkEventListener.noop(), () -> socket);
        MessageFactory messages = new MessageFactory();
        client.start();
        assertTrue(socket.connectStarted.await(1, TimeUnit.SECONDS));

        SendReceipt first = client.send(messages.actionRequest(new ActionRequest("MOVE_UNIT", Map.of())));
        SendReceipt second = client.send(messages.actionRequest(new ActionRequest("END_TURN", Map.of())));

        assertEquals(SendStatus.QUEUED, first.status());
        assertEquals(SendStatus.QUEUE_FULL, second.status());
        assertEquals(1, client.queuedMessageCount());
        client.close();
        socket.releaseConnect.countDown();
        assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
        assertEquals(ClientConnectionState.CLOSED, client.state());
    }

    @Test
    void connectionFailureIsReportedAndRejectsLaterMessages() throws Exception {
        int unusedPort;
        try (ServerSocket reservation = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            unusedPort = reservation.getLocalPort();
        }
        RecordingListener listener = new RecordingListener(0);
        TcpClient client = new TcpClient(new TcpClientConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), unusedPort),
                MAX_FRAME_BYTES, 4, 500), new MessageCodec(), listener);

        client.start();

        assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
        assertEquals(ClientConnectionState.FAILED, client.state());
        assertEquals(1, listener.failures.size());
        assertEquals(ClientFailureCode.CONNECT_FAILED, listener.failures.get(0).code());
        SendReceipt receipt = new RemoteActionController(client).submit("END_TURN", Map.of());
        assertEquals(SendStatus.FAILED, receipt.status());
    }

    private static final class RecordingListener implements ClientNetworkEventListener {
        private final CountDownLatch sent;
        private final List<String> senderThreads = new CopyOnWriteArrayList<>();
        private final List<ClientNetworkFailure> failures = new CopyOnWriteArrayList<>();

        private RecordingListener(int expectedMessages) {
            sent = new CountDownLatch(expectedMessages);
        }

        @Override
        public void onMessageSent(MessageId messageId) {
            senderThreads.add(Thread.currentThread().getName());
            sent.countDown();
        }

        @Override
        public void onFailure(ClientNetworkFailure failure) {
            failures.add(failure);
        }
    }

    private static final class BlockingConnectSocket extends Socket {
        private final CountDownLatch connectStarted = new CountDownLatch(1);
        private final CountDownLatch releaseConnect = new CountDownLatch(1);

        @Override
        public void connect(SocketAddress endpoint, int timeout) throws IOException {
            connectStarted.countDown();
            try {
                releaseConnect.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new SocketException("connect interrupted");
            }
            if (isClosed()) throw new SocketException("socket closed");
            throw new ConnectException("test connector stopped");
        }
    }
}

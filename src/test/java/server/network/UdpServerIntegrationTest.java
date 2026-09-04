package server.network;

import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ActionRequest;
import protocol.message.CursorPositionBroadcast;
import protocol.message.HeartbeatAcknowledgement;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.PingRequest;
import protocol.message.PongResponse;
import protocol.message.RealtimeMessage;
import protocol.message.RealtimeMessageFactory;
import protocol.transport.RealtimeDatagramCodec;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UdpServerIntegrationTest {
    private static final int MAX_PAYLOAD_BYTES = 1_200;
    private final RealtimeDatagramCodec codec = new RealtimeDatagramCodec(MAX_PAYLOAD_BYTES);
    private final RealtimeMessageFactory messages = new RealtimeMessageFactory();

    @Test
    void pingIsCorrelatedAndMalformedTrafficDoesNotStopTheServer() throws Exception {
        RecordingEvents events = new RecordingEvents(0, 1);
        try (UdpServer server = server(Duration.ofSeconds(2), events);
             DatagramSocket client = client()) {
            server.start();
            client.connect(server.localAddress());
            MessageEnvelope<PingRequest> ping = messages.ping(41);

            sendRaw(client, new byte[]{(byte) 0xC3, 0x28});
            send(client, ping);
            MessageEnvelope<? extends RealtimeMessage> response = receive(client);

            assertEquals(PongResponse.class, response.payload().getClass());
            assertEquals(ping.messageId(), response.correlation().orElseThrow());
            assertEquals(41, ((PongResponse) response.payload()).sequence());
            assertTrue(events.discarded.await(2, TimeUnit.SECONDS));
            assertTrue(server.isRunning());
        }
    }

    @Test
    void heartbeatRegistersPeersAndCursorUsesLatestValueBroadcastSemantics() throws Exception {
        RecordingEvents events = new RecordingEvents(2, 0);
        try (UdpServer server = server(Duration.ofSeconds(2), events);
             DatagramSocket first = client();
             DatagramSocket second = client()) {
            server.start();
            first.connect(server.localAddress());
            second.connect(server.localAddress());

            send(first, messages.heartbeat(1));
            HeartbeatAcknowledgement firstAck =
                    (HeartbeatAcknowledgement) receive(first).payload();
            send(second, messages.heartbeat(1));
            HeartbeatAcknowledgement secondAck =
                    (HeartbeatAcknowledgement) receive(second).payload();
            assertTrue(events.available.await(2, TimeUnit.SECONDS));

            send(first, messages.cursorUpdate(9, 0.35, 0.8));
            CursorPositionBroadcast cursor = (CursorPositionBroadcast) receive(second).payload();

            assertEquals(firstAck.peerId(), cursor.peerId());
            assertFalse(secondAck.peerId().equals(cursor.peerId()));
            assertEquals(9, cursor.sequence());
            assertEquals(0.35, cursor.normalizedX());
            assertEquals(0.8, cursor.normalizedY());
            assertEquals(2, server.activePeerCount());
        }
    }

    @Test
    void unregisteredCursorAndStateChangingMessagesAreDiscarded() throws Exception {
        RecordingEvents events = new RecordingEvents(0, 2);
        try (UdpServer server = server(Duration.ofSeconds(2), events);
             DatagramSocket client = client()) {
            server.start();
            client.connect(server.localAddress());

            send(client, messages.cursorUpdate(1, 0.5, 0.5));
            MessageEnvelope<ActionRequest> action = new MessageFactory().actionRequest(
                    new ActionRequest("MOVE_UNIT", Map.of("unitId", "u1")));
            sendRaw(client, new MessageCodec().encode(action).getBytes(StandardCharsets.UTF_8));

            assertTrue(events.discarded.await(2, TimeUnit.SECONDS));
            assertEquals(0, server.activePeerCount());
            assertTrue(events.discards.stream().anyMatch(discard ->
                    discard.reason() == UdpPacketDiscardReason.UNREGISTERED_PEER));
            assertTrue(events.discards.stream().anyMatch(discard ->
                    discard.reason() == UdpPacketDiscardReason.MALFORMED));
        }
    }

    @Test
    void peerExpiresWhenHeartbeatsStopWithoutStoppingTheServer() throws Exception {
        ExpiryEvents events = new ExpiryEvents();
        try (UdpServer server = server(Duration.ofMillis(80), events);
             DatagramSocket client = client()) {
            server.start();
            client.connect(server.localAddress());

            send(client, messages.heartbeat(1));
            receive(client);

            assertTrue(events.expired.await(2, TimeUnit.SECONDS));
            assertEquals(0, server.activePeerCount());
            assertTrue(server.isRunning());
        }
    }

    private UdpServer server(Duration peerTimeout, UdpServerEventListener events) {
        return new UdpServer(new UdpServerConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                MAX_PAYLOAD_BYTES, 20, peerTimeout, Duration.ofSeconds(2)), events);
    }

    private static DatagramSocket client() throws Exception {
        DatagramSocket socket = new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        socket.setSoTimeout(2_000);
        return socket;
    }

    private void send(DatagramSocket socket, MessageEnvelope<? extends RealtimeMessage> message)
            throws Exception {
        sendRaw(socket, codec.encode(message));
    }

    private static void sendRaw(DatagramSocket socket, byte[] payload) throws Exception {
        socket.send(new DatagramPacket(payload, payload.length));
    }

    private MessageEnvelope<? extends RealtimeMessage> receive(DatagramSocket socket) throws Exception {
        byte[] payload = new byte[MAX_PAYLOAD_BYTES + 1];
        DatagramPacket datagram = new DatagramPacket(payload, payload.length);
        socket.receive(datagram);
        return codec.decode(datagram.getData(), datagram.getLength());
    }

    private static final class RecordingEvents implements UdpServerEventListener {
        private final CountDownLatch available;
        private final CountDownLatch discarded;
        private final CopyOnWriteArrayList<UdpDiscardedPacket> discards = new CopyOnWriteArrayList<>();

        private RecordingEvents(int peers, int discardedPackets) {
            available = new CountDownLatch(peers);
            discarded = new CountDownLatch(discardedPackets);
        }

        @Override
        public void onPeerAvailable(UdpPeerInfo peer) {
            available.countDown();
        }

        @Override
        public void onPacketDiscarded(UdpDiscardedPacket packet) {
            discards.add(packet);
            discarded.countDown();
        }
    }

    private static final class ExpiryEvents implements UdpServerEventListener {
        private final CountDownLatch expired = new CountDownLatch(1);

        @Override
        public void onPeerExpired(UdpPeerInfo peer) {
            expired.countDown();
        }
    }
}

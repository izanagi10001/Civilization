package client.network;

import org.junit.jupiter.api.Test;
import protocol.message.CursorPositionBroadcast;
import protocol.message.HeartbeatAcknowledgement;
import protocol.message.MessageEnvelope;
import protocol.message.RealtimeMessage;
import server.network.UdpServer;
import server.network.UdpServerConfiguration;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UdpClientIntegrationTest {
    private static final int MAX_PAYLOAD_BYTES = 1_200;

    @Test
    void clientHeartbeatsMeasuresPingAndClosesBothWorkers() throws Exception {
        RecordingEvents events = new RecordingEvents(1, 1, 0);
        try (UdpServer server = server()) {
            server.start();
            UdpClient client = client(server, events);
            try {
                client.start();
                assertTrue(events.heartbeat.await(2, TimeUnit.SECONDS));
                assertTrue(client.peerId().isPresent());

                SendReceipt receipt = client.ping();

                assertTrue(receipt.accepted());
                assertTrue(events.ping.await(2, TimeUnit.SECONDS));
                assertEquals(0, events.roundTrips.get(0).sequence());
                assertTrue(events.roundTrips.get(0).latency().compareTo(Duration.ofSeconds(2)) < 0);
                assertEquals(UdpClientState.RUNNING, client.state());
            } finally {
                client.close();
                assertTrue(client.awaitTermination(Duration.ofSeconds(2)));
                assertEquals(UdpClientState.CLOSED, client.state());
            }
        }
    }

    @Test
    void registeredClientsRelayCursorWithoutSharingCriticalState() throws Exception {
        RecordingEvents firstEvents = new RecordingEvents(1, 0, 0);
        RecordingEvents secondEvents = new RecordingEvents(1, 0, 1);
        try (UdpServer server = server()) {
            server.start();
            UdpClient first = client(server, firstEvents);
            UdpClient second = client(server, secondEvents);
            try {
                first.start();
                second.start();
                assertTrue(firstEvents.heartbeat.await(2, TimeUnit.SECONDS));
                assertTrue(secondEvents.heartbeat.await(2, TimeUnit.SECONDS));

                SendReceipt receipt = first.updateCursor(0.1, 0.9);

                assertTrue(receipt.accepted());
                assertTrue(secondEvents.cursor.await(2, TimeUnit.SECONDS));
                CursorPositionBroadcast position = secondEvents.cursorPositions.get(0);
                assertEquals(first.peerId().orElseThrow(), position.peerId());
                assertEquals(0.1, position.normalizedX());
                assertEquals(0.9, position.normalizedY());
                assertTrue(firstEvents.cursorPositions.isEmpty());
            } finally {
                first.close();
                second.close();
                assertTrue(first.awaitTermination(Duration.ofSeconds(2)));
                assertTrue(second.awaitTermination(Duration.ofSeconds(2)));
            }
        }
    }

    private static UdpServer server() {
        return new UdpServer(new UdpServerConfiguration(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
                MAX_PAYLOAD_BYTES, 20, Duration.ofSeconds(2), Duration.ofSeconds(2)));
    }

    private static UdpClient client(UdpServer server, RecordingEvents events) {
        return new UdpClient(new UdpClientConfiguration(server.localAddress(), MAX_PAYLOAD_BYTES,
                8, 20, Duration.ofMillis(100)), events);
    }

    private static final class RecordingEvents implements UdpClientEventListener {
        private final CountDownLatch heartbeat;
        private final CountDownLatch ping;
        private final CountDownLatch cursor;
        private final List<PingRoundTrip> roundTrips = new CopyOnWriteArrayList<>();
        private final List<CursorPositionBroadcast> cursorPositions = new CopyOnWriteArrayList<>();

        private RecordingEvents(int heartbeatMessages, int pings, int cursors) {
            heartbeat = new CountDownLatch(heartbeatMessages);
            ping = new CountDownLatch(pings);
            cursor = new CountDownLatch(cursors);
        }

        @Override
        public void onMessage(MessageEnvelope<? extends RealtimeMessage> message) {
            if (message.payload() instanceof HeartbeatAcknowledgement) heartbeat.countDown();
            if (message.payload() instanceof CursorPositionBroadcast position) {
                cursorPositions.add(position);
                cursor.countDown();
            }
        }

        @Override
        public void onRoundTripMeasured(PingRoundTrip roundTrip) {
            roundTrips.add(roundTrip);
            ping.countDown();
        }
    }
}

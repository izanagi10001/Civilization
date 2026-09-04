package server.network;

import protocol.message.CursorUpdateSignal;
import protocol.message.HeartbeatSignal;
import protocol.message.MessageEnvelope;
import protocol.message.MessageType;
import protocol.message.PingRequest;
import protocol.message.RealtimeMessage;
import protocol.message.RealtimeMessageFactory;
import protocol.transport.DatagramPayloadException;
import protocol.transport.RealtimeDatagramCodec;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class UdpServer implements AutoCloseable {
    private final Object sendMonitor = new Object();
    private final UdpServerConfiguration configuration;
    private final RealtimeDatagramCodec codec;
    private final RealtimeMessageFactory messages;
    private final UdpServerEventListener eventListener;
    private final Clock clock;
    private final ConcurrentHashMap<InetSocketAddress, UdpPeerInfo> peers = new ConcurrentHashMap<>();
    private final AtomicReference<State> state = new AtomicReference<>(State.NEW);
    private final CountDownLatch terminated = new CountDownLatch(1);
    private volatile DatagramSocket socket;
    private volatile Thread listenerThread;

    public UdpServer(UdpServerConfiguration configuration) {
        this(configuration, new RealtimeDatagramCodec(configuration.maximumPayloadBytes()),
                new RealtimeMessageFactory(), UdpServerEventListener.noop(), Clock.systemUTC());
    }

    public UdpServer(UdpServerConfiguration configuration, UdpServerEventListener eventListener) {
        this(configuration, new RealtimeDatagramCodec(configuration.maximumPayloadBytes()),
                new RealtimeMessageFactory(), eventListener, Clock.systemUTC());
    }

    UdpServer(
            UdpServerConfiguration configuration,
            RealtimeDatagramCodec codec,
            RealtimeMessageFactory messages,
            UdpServerEventListener eventListener,
            Clock clock
    ) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.eventListener = Objects.requireNonNull(eventListener, "eventListener");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized void start() throws SocketException {
        if (!state.compareAndSet(State.NEW, State.RUNNING)) {
            throw new IllegalStateException("server can only be started once");
        }
        DatagramSocket candidate = new DatagramSocket(null);
        try {
            candidate.setReuseAddress(true);
            candidate.bind(configuration.bindAddress());
            candidate.setSoTimeout(configuration.receivePollMillis());
            socket = candidate;
            Thread thread = new Thread(() -> receiveLoop(candidate), "udp-server-listener");
            listenerThread = thread;
            thread.start();
            notifyStarted(localAddress());
        } catch (SocketException | RuntimeException exception) {
            state.set(State.STOPPED);
            candidate.close();
            terminated.countDown();
            throw exception;
        }
    }

    public boolean isRunning() {
        return state.get() == State.RUNNING;
    }

    public InetSocketAddress localAddress() {
        DatagramSocket current = socket;
        if (current == null || !current.isBound()) throw new IllegalStateException("server is not bound");
        return (InetSocketAddress) current.getLocalSocketAddress();
    }

    public int activePeerCount() {
        return peers.size();
    }

    public List<UdpPeerInfo> activePeers() {
        return List.copyOf(peers.values());
    }

    public boolean awaitTermination(Duration timeout) throws InterruptedException {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative()) throw new IllegalArgumentException("timeout cannot be negative");
        return terminated.await(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    @Override
    public synchronized void close() {
        State previous = state.getAndSet(State.STOPPED);
        if (previous == State.STOPPED) return;
        DatagramSocket current = socket;
        if (current != null) current.close();
        Thread thread = listenerThread;
        if (thread != null && thread != Thread.currentThread()) thread.interrupt();
        if (previous == State.NEW) {
            terminated.countDown();
            return;
        }
        awaitListener();
    }

    private void receiveLoop(DatagramSocket listener) {
        byte[] buffer = new byte[configuration.maximumPayloadBytes() + 1];
        try {
            while (state.get() == State.RUNNING) {
                DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
                try {
                    listener.receive(datagram);
                    receive(datagram);
                } catch (SocketTimeoutException ignored) {
                    pruneExpiredPeers();
                } catch (SocketException exception) {
                    if (state.get() == State.RUNNING) notifyFailure("receive", exception);
                    return;
                } catch (IOException exception) {
                    notifyFailure("receive", exception);
                } catch (RuntimeException exception) {
                    notifyFailure("process", exception);
                }
            }
        } finally {
            state.set(State.STOPPED);
            listener.close();
            peers.clear();
            terminated.countDown();
            notifyStopped();
        }
    }

    private void receive(DatagramPacket datagram) {
        InetSocketAddress source = (InetSocketAddress) datagram.getSocketAddress();
        if (datagram.getLength() > configuration.maximumPayloadBytes()) {
            discard(source, UdpPacketDiscardReason.OVERSIZED, "Datagram exceeds the configured payload limit");
            return;
        }
        MessageEnvelope<? extends RealtimeMessage> message;
        try {
            message = codec.decode(datagram.getData(), datagram.getLength());
        } catch (DatagramPayloadException exception) {
            discard(source, UdpPacketDiscardReason.MALFORMED,
                    exception.code() + ": " + exception.getMessage());
            return;
        }
        switch (message.type()) {
            case PING_REQUEST -> respondToPing(source, cast(message, PingRequest.class));
            case HEARTBEAT_SIGNAL -> acceptHeartbeat(source, cast(message, HeartbeatSignal.class));
            case CURSOR_UPDATE_SIGNAL -> relayCursor(source, cast(message, CursorUpdateSignal.class));
            default -> discard(source, UdpPacketDiscardReason.UNEXPECTED_TYPE,
                    "Server cannot accept UDP message type " + message.type());
        }
    }

    private void respondToPing(InetSocketAddress source, MessageEnvelope<PingRequest> request) {
        send(source, messages.pong(request));
    }

    private void acceptHeartbeat(InetSocketAddress source, MessageEnvelope<HeartbeatSignal> request) {
        Instant now = clock.instant();
        AtomicReference<UdpPeerInfo> created = new AtomicReference<>();
        UdpPeerInfo peer = peers.compute(source, (address, existing) -> {
            if (existing != null) return existing.seenAt(now);
            UdpPeerInfo available = new UdpPeerInfo(UUID.randomUUID().toString(), address, now, now);
            created.set(available);
            return available;
        });
        if (created.get() != null) notifyPeerAvailable(created.get());
        send(source, messages.heartbeatAcknowledgement(request, peer.id()));
    }

    private void relayCursor(InetSocketAddress source, MessageEnvelope<CursorUpdateSignal> request) {
        Instant now = clock.instant();
        AtomicReference<UdpPeerInfo> sender = new AtomicReference<>();
        peers.computeIfPresent(source, (address, existing) -> {
            if (expired(existing, now)) return null;
            UdpPeerInfo refreshed = existing.seenAt(now);
            sender.set(refreshed);
            return refreshed;
        });
        UdpPeerInfo sourcePeer = sender.get();
        if (sourcePeer == null) {
            discard(source, UdpPacketDiscardReason.UNREGISTERED_PEER,
                    "A heartbeat acknowledgement is required before cursor updates");
            return;
        }
        MessageEnvelope<? extends RealtimeMessage> broadcast =
                messages.cursorPosition(sourcePeer.id(), request.payload());
        peers.values().stream()
                .filter(peer -> !peer.remoteAddress().equals(source))
                .filter(peer -> !expired(peer, now))
                .forEach(peer -> send(peer.remoteAddress(), broadcast));
    }

    private void pruneExpiredPeers() {
        Instant now = clock.instant();
        peers.forEach((address, peer) -> {
            if (expired(peer, now) && peers.remove(address, peer)) notifyPeerExpired(peer);
        });
    }

    private boolean expired(UdpPeerInfo peer, Instant now) {
        return Duration.between(peer.lastSeenAt(), now).compareTo(configuration.peerTimeout()) > 0;
    }

    private void send(InetSocketAddress destination, MessageEnvelope<? extends RealtimeMessage> message) {
        DatagramSocket current = socket;
        if (current == null || current.isClosed() || state.get() != State.RUNNING) return;
        try {
            byte[] payload = codec.encode(message);
            DatagramPacket datagram = new DatagramPacket(payload, payload.length, destination);
            synchronized (sendMonitor) {
                current.send(datagram);
            }
        } catch (IOException | RuntimeException exception) {
            notifyFailure("send", exception);
        }
    }

    private void awaitListener() {
        Thread thread = listenerThread;
        if (thread == null || thread == Thread.currentThread()) return;
        try {
            thread.join(configuration.shutdownTimeout().toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private void discard(InetSocketAddress source, UdpPacketDiscardReason reason, String detail) {
        try {
            eventListener.onPacketDiscarded(new UdpDiscardedPacket(source, reason, detail));
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyStarted(InetSocketAddress address) {
        try {
            eventListener.onServerStarted(address);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyStopped() {
        try {
            eventListener.onServerStopped();
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyPeerAvailable(UdpPeerInfo peer) {
        try {
            eventListener.onPeerAvailable(peer);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyPeerExpired(UdpPeerInfo peer) {
        try {
            eventListener.onPeerExpired(peer);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyFailure(String operation, Throwable failure) {
        try {
            eventListener.onServerFailure(operation, failure);
        } catch (RuntimeException ignored) {
        }
    }

    private static <T extends RealtimeMessage> MessageEnvelope<T> cast(
            MessageEnvelope<? extends RealtimeMessage> message,
            Class<T> payloadType
    ) {
        return new MessageEnvelope<>(message.protocolVersion(), message.messageId(), message.correlationId(),
                message.createdAt(), message.kind(), message.type(), payloadType.cast(message.payload()));
    }

    private enum State {
        NEW,
        RUNNING,
        STOPPED
    }
}

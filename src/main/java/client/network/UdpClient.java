package client.network;

import protocol.message.CursorUpdateSignal;
import protocol.message.HeartbeatAcknowledgement;
import protocol.message.MessageEnvelope;
import protocol.message.MessageId;
import protocol.message.PingRequest;
import protocol.message.PongResponse;
import protocol.message.RealtimeMessage;
import protocol.message.RealtimeMessageFactory;
import protocol.transport.DatagramPayloadException;
import protocol.transport.RealtimeDatagramCodec;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.PortUnreachableException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public final class UdpClient implements AutoCloseable {
    private final Object lifecycleMonitor = new Object();
    private final UdpClientConfiguration configuration;
    private final RealtimeDatagramCodec codec;
    private final RealtimeMessageFactory messages;
    private final UdpClientEventListener eventListener;
    private final ArrayBlockingQueue<OutboundDatagram> outbound;
    private final ConcurrentHashMap<MessageId, PingFlight> pendingPings = new ConcurrentHashMap<>();
    private final AtomicLong heartbeatSequence = new AtomicLong();
    private final AtomicLong pingSequence = new AtomicLong();
    private final AtomicLong cursorSequence = new AtomicLong();
    private final CountDownLatch terminated = new CountDownLatch(1);
    private volatile UdpClientState state = UdpClientState.NEW;
    private volatile DatagramSocket socket;
    private volatile Thread senderThread;
    private volatile Thread receiverThread;
    private volatile String peerId;
    private int activeWorkers;

    public UdpClient(UdpClientConfiguration configuration) {
        this(configuration, new RealtimeDatagramCodec(configuration.maximumPayloadBytes()),
                new RealtimeMessageFactory(), UdpClientEventListener.noop());
    }

    public UdpClient(UdpClientConfiguration configuration, UdpClientEventListener eventListener) {
        this(configuration, new RealtimeDatagramCodec(configuration.maximumPayloadBytes()),
                new RealtimeMessageFactory(), eventListener);
    }

    UdpClient(
            UdpClientConfiguration configuration,
            RealtimeDatagramCodec codec,
            RealtimeMessageFactory messages,
            UdpClientEventListener eventListener
    ) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.eventListener = Objects.requireNonNull(eventListener, "eventListener");
        outbound = new ArrayBlockingQueue<>(configuration.outboundQueueCapacity());
    }

    public void start() throws SocketException {
        DatagramSocket candidate = new DatagramSocket();
        UdpClientState previous;
        synchronized (lifecycleMonitor) {
            if (state != UdpClientState.NEW) {
                candidate.close();
                throw new IllegalStateException("client can only be started once");
            }
            try {
                candidate.connect(configuration.serverAddress());
                candidate.setSoTimeout(configuration.receivePollMillis());
            } catch (SocketException exception) {
                candidate.close();
                state = UdpClientState.FAILED;
                terminated.countDown();
                notifyFailure(UdpClientFailureCode.START_FAILED, exception);
                throw exception;
            }
            previous = state;
            state = UdpClientState.RUNNING;
            socket = candidate;
            senderThread = new Thread(() -> sendLoop(candidate), "udp-client-sender");
            receiverThread = new Thread(() -> receiveLoop(candidate), "udp-client-listener");
            activeWorkers = 2;
        }
        notifyStateChanged(previous, UdpClientState.RUNNING);
        try {
            receiverThread.start();
            senderThread.start();
        } catch (RuntimeException exception) {
            fail(UdpClientFailureCode.WORKER_FAILED, exception);
            throw exception;
        }
    }

    public SendReceipt ping() {
        return enqueue(messages.ping(pingSequence.getAndIncrement()), false);
    }

    public SendReceipt updateCursor(double normalizedX, double normalizedY) {
        return enqueue(messages.cursorUpdate(cursorSequence.getAndIncrement(), normalizedX, normalizedY), true);
    }

    public UdpClientState state() {
        return state;
    }

    public Optional<String> peerId() {
        return Optional.ofNullable(peerId);
    }

    public int queuedMessageCount() {
        return outbound.size();
    }

    public boolean awaitTermination(Duration timeout) throws InterruptedException {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative()) throw new IllegalArgumentException("timeout cannot be negative");
        return terminated.await(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    @Override
    public void close() {
        UdpClientState previous;
        synchronized (lifecycleMonitor) {
            if (state == UdpClientState.CLOSED || state == UdpClientState.FAILED
                    || state == UdpClientState.CLOSING) return;
            previous = state;
            state = UdpClientState.CLOSING;
            outbound.clear();
            pendingPings.clear();
        }
        notifyStateChanged(previous, UdpClientState.CLOSING);
        if (previous == UdpClientState.NEW) {
            completeClosed();
            return;
        }
        terminateTransport();
    }

    private SendReceipt enqueue(MessageEnvelope<? extends RealtimeMessage> message, boolean replaceOlderCursor) {
        OutboundDatagram datagram;
        try {
            datagram = new OutboundDatagram(message, codec.encode(message));
        } catch (DatagramPayloadException exception) {
            return new SendReceipt(message.messageId(), SendStatus.FAILED, outbound.size(),
                    exception.code() + ": " + exception.getMessage());
        }
        synchronized (lifecycleMonitor) {
            if (state == UdpClientState.NEW) {
                return receipt(message, SendStatus.NOT_STARTED, "UDP client has not been started");
            }
            if (state == UdpClientState.CLOSING || state == UdpClientState.CLOSED) {
                return receipt(message, SendStatus.CLOSED, "UDP client is closed");
            }
            if (state == UdpClientState.FAILED) {
                return receipt(message, SendStatus.FAILED, "UDP client has failed");
            }
            if (replaceOlderCursor) {
                outbound.removeIf(item -> item.message().payload() instanceof CursorUpdateSignal);
            }
            return outbound.offer(datagram)
                    ? receipt(message, SendStatus.QUEUED, "Datagram queued for best-effort delivery")
                    : receipt(message, SendStatus.QUEUE_FULL, "UDP outbound queue is full");
        }
    }

    private void sendLoop(DatagramSocket transport) {
        long intervalNanos = configuration.heartbeatInterval().toNanos();
        long nextHeartbeat = System.nanoTime();
        try {
            while (state == UdpClientState.RUNNING) {
                long waitNanos = Math.max(0, nextHeartbeat - System.nanoTime());
                OutboundDatagram datagram = outbound.poll(waitNanos, TimeUnit.NANOSECONDS);
                if (state != UdpClientState.RUNNING) return;
                long now = System.nanoTime();
                if (now >= nextHeartbeat) {
                    send(transport, outbound(messages.heartbeat(heartbeatSequence.getAndIncrement())));
                    nextHeartbeat = now + intervalNanos;
                }
                if (datagram != null) send(transport, datagram);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException exception) {
            if (state == UdpClientState.RUNNING) fail(UdpClientFailureCode.WORKER_FAILED, exception);
        } finally {
            workerFinished();
        }
    }

    private void receiveLoop(DatagramSocket transport) {
        byte[] buffer = new byte[configuration.maximumPayloadBytes() + 1];
        try {
            while (state == UdpClientState.RUNNING) {
                DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
                try {
                    transport.receive(datagram);
                    receive(datagram);
                } catch (SocketTimeoutException ignored) {
                } catch (PortUnreachableException exception) {
                    notifyFailure(UdpClientFailureCode.RECEIVE_FAILED, exception);
                } catch (SocketException exception) {
                    if (state == UdpClientState.RUNNING) fail(UdpClientFailureCode.RECEIVE_FAILED, exception);
                    return;
                } catch (IOException exception) {
                    notifyFailure(UdpClientFailureCode.RECEIVE_FAILED, exception);
                }
            }
        } catch (RuntimeException exception) {
            if (state == UdpClientState.RUNNING) fail(UdpClientFailureCode.WORKER_FAILED, exception);
        } finally {
            workerFinished();
        }
    }

    private OutboundDatagram outbound(MessageEnvelope<? extends RealtimeMessage> message) {
        try {
            return new OutboundDatagram(message, codec.encode(message));
        } catch (DatagramPayloadException exception) {
            throw new IllegalStateException("internally generated realtime message exceeds UDP limit", exception);
        }
    }

    private void send(DatagramSocket transport, OutboundDatagram datagram) {
        MessageEnvelope<? extends RealtimeMessage> message = datagram.message();
        PingFlight ping = null;
        if (message.payload() instanceof PingRequest request) {
            ping = new PingFlight(request.sequence(), System.nanoTime());
            pendingPings.put(message.messageId(), ping);
        }
        try {
            byte[] payload = datagram.payload();
            transport.send(new DatagramPacket(payload, payload.length));
        } catch (IOException exception) {
            if (ping != null) pendingPings.remove(message.messageId(), ping);
            notifyFailure(UdpClientFailureCode.SEND_FAILED, exception);
        }
    }

    private void receive(DatagramPacket datagram) {
        if (datagram.getLength() > configuration.maximumPayloadBytes()) {
            notifyDiscard("OVERSIZED", "Datagram exceeds the configured payload limit");
            return;
        }
        MessageEnvelope<? extends RealtimeMessage> message;
        try {
            message = codec.decode(datagram.getData(), datagram.getLength());
        } catch (DatagramPayloadException exception) {
            notifyDiscard(exception.code().name(), exception.getMessage());
            return;
        }
        switch (message.type()) {
            case PONG_RESPONSE -> {
                if (!acceptPong(message, (PongResponse) message.payload())) return;
            }
            case HEARTBEAT_ACKNOWLEDGEMENT ->
                    peerId = ((HeartbeatAcknowledgement) message.payload()).peerId();
            case CURSOR_POSITION_BROADCAST -> {
            }
            default -> {
                notifyDiscard("UNEXPECTED_TYPE", "Client cannot accept UDP message type " + message.type());
                return;
            }
        }
        notifyMessage(message);
    }

    private boolean acceptPong(MessageEnvelope<? extends RealtimeMessage> response, PongResponse pong) {
        MessageId correlationId = response.correlation().orElse(null);
        PingFlight flight = correlationId == null ? null : pendingPings.remove(correlationId);
        if (flight == null || flight.sequence() != pong.sequence()) {
            notifyDiscard("UNKNOWN_CORRELATION", "Pong does not match a pending ping");
            return false;
        }
        notifyRoundTrip(new PingRoundTrip(pong.sequence(),
                Duration.ofNanos(Math.max(0, System.nanoTime() - flight.startedAtNanos()))));
        return true;
    }

    private void fail(UdpClientFailureCode code, Throwable failure) {
        UdpClientState previous;
        synchronized (lifecycleMonitor) {
            if (state == UdpClientState.CLOSING || state == UdpClientState.CLOSED
                    || state == UdpClientState.FAILED) return;
            previous = state;
            state = UdpClientState.FAILED;
            outbound.clear();
            pendingPings.clear();
        }
        notifyFailure(code, failure);
        notifyStateChanged(previous, UdpClientState.FAILED);
        terminateTransport();
    }

    private void terminateTransport() {
        DatagramSocket current = socket;
        if (current != null) current.close();
        interruptOther(senderThread);
        interruptOther(receiverThread);
    }

    private void workerFinished() {
        boolean complete;
        synchronized (lifecycleMonitor) {
            if (activeWorkers < 1) return;
            activeWorkers--;
            complete = activeWorkers == 0;
        }
        if (complete) completeClosed();
    }

    private void completeClosed() {
        UdpClientState previous = null;
        synchronized (lifecycleMonitor) {
            if (state != UdpClientState.FAILED && state != UdpClientState.CLOSED) {
                previous = state;
                state = UdpClientState.CLOSED;
            }
        }
        if (previous != null) notifyStateChanged(previous, UdpClientState.CLOSED);
        terminated.countDown();
    }

    private SendReceipt receipt(
            MessageEnvelope<? extends RealtimeMessage> message,
            SendStatus status,
            String detail
    ) {
        return new SendReceipt(message.messageId(), status, outbound.size(), detail);
    }

    private void notifyStateChanged(UdpClientState previous, UdpClientState current) {
        try {
            eventListener.onStateChanged(previous, current);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyMessage(MessageEnvelope<? extends RealtimeMessage> message) {
        try {
            eventListener.onMessage(message);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyRoundTrip(PingRoundTrip roundTrip) {
        try {
            eventListener.onRoundTripMeasured(roundTrip);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyDiscard(String reason, String detail) {
        try {
            eventListener.onDatagramDiscarded(new UdpClientDiscard(reason, detail));
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyFailure(UdpClientFailureCode code, Throwable failure) {
        String detail = failure.getClass().getSimpleName() + ": "
                + Objects.requireNonNullElse(failure.getMessage(), "no detail");
        try {
            eventListener.onFailure(new UdpClientFailure(code, detail));
        } catch (RuntimeException ignored) {
        }
    }

    private static void interruptOther(Thread thread) {
        if (thread != null && thread != Thread.currentThread()) thread.interrupt();
    }

    private record OutboundDatagram(
            MessageEnvelope<? extends RealtimeMessage> message,
            byte[] payload
    ) {
        private OutboundDatagram {
            Objects.requireNonNull(message, "message");
            payload = Objects.requireNonNull(payload, "payload").clone();
        }

        @Override
        public byte[] payload() {
            return payload.clone();
        }
    }

    private record PingFlight(long sequence, long startedAtNanos) {
    }
}

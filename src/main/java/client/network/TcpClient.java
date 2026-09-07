package client.network;

import protocol.json.MessageCodec;
import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class TcpClient implements ClientMessageSender, AutoCloseable {
    private final Object lifecycleMonitor = new Object();
    private final TcpClientConfiguration configuration;
    private final MessageCodec codec;
    private final ClientNetworkEventListener eventListener;
    private final ClientInboundMessageListener inboundMessageListener;
    private final ClientSocketFactory socketFactory;
    private final ArrayBlockingQueue<MessageEnvelope<? extends ProtocolMessage>> outboundMessages;
    private final CountDownLatch connectedOrTerminated = new CountDownLatch(1);
    private final CountDownLatch terminated = new CountDownLatch(1);
    private volatile ClientConnectionState state = ClientConnectionState.NEW;
    private volatile Socket socket;
    private volatile Thread outboundThread;
    private volatile Thread inboundThread;
    private int activeWorkers;

    public TcpClient(TcpClientConfiguration configuration) {
        this(configuration, new MessageCodec(), ClientNetworkEventListener.noop(),
                ClientInboundMessageListener.noop(), Socket::new);
    }

    public TcpClient(
            TcpClientConfiguration configuration,
            MessageCodec codec,
            ClientNetworkEventListener eventListener
    ) {
        this(configuration, codec, eventListener, ClientInboundMessageListener.noop(), Socket::new);
    }

    public TcpClient(
            TcpClientConfiguration configuration,
            MessageCodec codec,
            ClientNetworkEventListener eventListener,
            ClientInboundMessageListener inboundMessageListener
    ) {
        this(configuration, codec, eventListener, inboundMessageListener, Socket::new);
    }

    TcpClient(
            TcpClientConfiguration configuration,
            MessageCodec codec,
            ClientNetworkEventListener eventListener,
            ClientSocketFactory socketFactory
    ) {
        this(configuration, codec, eventListener, ClientInboundMessageListener.noop(), socketFactory);
    }

    TcpClient(
            TcpClientConfiguration configuration,
            MessageCodec codec,
            ClientNetworkEventListener eventListener,
            ClientInboundMessageListener inboundMessageListener,
            ClientSocketFactory socketFactory
    ) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.eventListener = Objects.requireNonNull(eventListener, "eventListener");
        this.inboundMessageListener = Objects.requireNonNull(inboundMessageListener, "inboundMessageListener");
        this.socketFactory = Objects.requireNonNull(socketFactory, "socketFactory");
        outboundMessages = new ArrayBlockingQueue<>(configuration.outboundQueueCapacity());
    }

    public void start() {
        Thread thread;
        synchronized (lifecycleMonitor) {
            if (state != ClientConnectionState.NEW) throw new IllegalStateException("client can only be started once");
            state = ClientConnectionState.CONNECTING;
            thread = new Thread(this::connectAndWrite, "tcp-client-outbound");
            outboundThread = thread;
            activeWorkers = 1;
        }
        notifyStateChanged(ClientConnectionState.NEW, ClientConnectionState.CONNECTING);
        try {
            thread.start();
        } catch (RuntimeException exception) {
            fail(ClientFailureCode.WORKER_FAILED, exception);
            workerFinished();
            throw exception;
        }
    }

    @Override
    public SendReceipt send(MessageEnvelope<? extends ProtocolMessage> message) {
        Objects.requireNonNull(message, "message");
        synchronized (lifecycleMonitor) {
            return switch (state) {
                case NEW -> receipt(message, SendStatus.NOT_STARTED, "Client has not been started");
                case CONNECTING, CONNECTED -> outboundMessages.offer(message)
                        ? receipt(message, SendStatus.QUEUED, "Message queued for asynchronous delivery")
                        : receipt(message, SendStatus.QUEUE_FULL, "Outbound queue is full");
                case CLOSING, CLOSED -> receipt(message, SendStatus.CLOSED, "Client is closed");
                case FAILED -> receipt(message, SendStatus.FAILED, "Client connection has failed");
            };
        }
    }

    public ClientConnectionState state() {
        return state;
    }

    public int queuedMessageCount() {
        return outboundMessages.size();
    }

    public boolean awaitConnected(Duration timeout) throws InterruptedException {
        await(connectedOrTerminated, timeout);
        return state == ClientConnectionState.CONNECTED;
    }

    public boolean awaitTermination(Duration timeout) throws InterruptedException {
        return await(terminated, timeout);
    }

    @Override
    public void close() {
        ClientConnectionState previous;
        synchronized (lifecycleMonitor) {
            if (state == ClientConnectionState.CLOSED || state == ClientConnectionState.FAILED
                    || state == ClientConnectionState.CLOSING) return;
            previous = state;
            state = ClientConnectionState.CLOSING;
            outboundMessages.clear();
        }
        notifyStateChanged(previous, ClientConnectionState.CLOSING);
        if (previous == ClientConnectionState.NEW) {
            completeClosed();
        } else {
            terminateTransport();
        }
    }

    private void connectAndWrite() {
        ClientFailureCode activeFailure = ClientFailureCode.CONNECT_FAILED;
        try {
            Socket candidate = socketFactory.create();
            synchronized (lifecycleMonitor) {
                if (state != ClientConnectionState.CONNECTING) {
                    closeSocket(candidate);
                    return;
                }
                socket = candidate;
            }
            candidate.connect(configuration.serverAddress(), configuration.connectTimeoutMillis());
            candidate.setTcpNoDelay(true);
            candidate.setKeepAlive(true);
            MessageFrameReader reader = new MessageFrameReader(
                    new BufferedInputStream(candidate.getInputStream()), configuration.maximumFrameBytes());
            MessageFrameWriter writer = new MessageFrameWriter(
                    new BufferedOutputStream(candidate.getOutputStream()), configuration.maximumFrameBytes());
            ClientInboundReader inboundReader = new ClientInboundReader(reader, codec, inboundMessageListener,
                    () -> state == ClientConnectionState.CONNECTED, this::fail, this::workerFinished);
            Thread readerThread = new Thread(inboundReader, "tcp-client-inbound");
            if (!activateConnection(readerThread)) return;
            try {
                readerThread.start();
            } catch (RuntimeException exception) {
                workerFinished();
                fail(ClientFailureCode.WORKER_FAILED, exception);
                return;
            }
            activeFailure = ClientFailureCode.WRITE_FAILED;
            while (state == ClientConnectionState.CONNECTED) {
                MessageEnvelope<? extends ProtocolMessage> message = outboundMessages.take();
                if (state != ClientConnectionState.CONNECTED) break;
                writer.write(codec.encode(message));
                notifyMessageSent(message.messageId());
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            if (!isTerminating()) fail(ClientFailureCode.WORKER_FAILED, exception);
        } catch (IOException | RuntimeException exception) {
            if (!isTerminating()) fail(activeFailure, exception);
        } finally {
            closeSocket(socket);
            workerFinished();
        }
    }

    private boolean activateConnection(Thread readerThread) {
        synchronized (lifecycleMonitor) {
            if (state != ClientConnectionState.CONNECTING) return false;
            inboundThread = Objects.requireNonNull(readerThread, "readerThread");
            activeWorkers++;
            state = ClientConnectionState.CONNECTED;
        }
        notifyStateChanged(ClientConnectionState.CONNECTING, ClientConnectionState.CONNECTED);
        connectedOrTerminated.countDown();
        return true;
    }

    private void fail(ClientFailureCode code, Throwable failure) {
        String detail = Objects.requireNonNullElse(failure.getMessage(), "no detail");
        fail(code, failure.getClass().getSimpleName() + ": " + detail);
    }

    private void fail(ClientFailureCode code, String detail) {
        ClientConnectionState previous;
        synchronized (lifecycleMonitor) {
            if (state == ClientConnectionState.CLOSING || state == ClientConnectionState.CLOSED
                    || state == ClientConnectionState.FAILED) return;
            previous = state;
            state = ClientConnectionState.FAILED;
            outboundMessages.clear();
        }
        notifyFailure(new ClientNetworkFailure(code, detail));
        notifyStateChanged(previous, ClientConnectionState.FAILED);
        terminateTransport();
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
        ClientConnectionState previous = null;
        synchronized (lifecycleMonitor) {
            if (state != ClientConnectionState.FAILED && state != ClientConnectionState.CLOSED) {
                previous = state;
                state = ClientConnectionState.CLOSED;
            }
        }
        if (previous != null) notifyStateChanged(previous, ClientConnectionState.CLOSED);
        connectedOrTerminated.countDown();
        terminated.countDown();
    }

    private boolean isTerminating() {
        ClientConnectionState current = state;
        return current == ClientConnectionState.CLOSING || current == ClientConnectionState.CLOSED
                || current == ClientConnectionState.FAILED;
    }

    private SendReceipt receipt(
            MessageEnvelope<? extends ProtocolMessage> message,
            SendStatus status,
            String detail
    ) {
        return new SendReceipt(message.messageId(), status, outboundMessages.size(), detail);
    }

    private void notifyStateChanged(ClientConnectionState previous, ClientConnectionState current) {
        try {
            eventListener.onStateChanged(previous, current);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyMessageSent(protocol.message.MessageId messageId) {
        try {
            eventListener.onMessageSent(messageId);
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyFailure(ClientNetworkFailure failure) {
        try {
            eventListener.onFailure(failure);
        } catch (RuntimeException ignored) {
        }
    }

    private static boolean await(CountDownLatch latch, Duration timeout) throws InterruptedException {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative()) throw new IllegalArgumentException("timeout cannot be negative");
        return latch.await(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    private void terminateTransport() {
        closeSocket(socket);
        interruptOther(outboundThread);
        interruptOther(inboundThread);
    }

    private static void interruptOther(Thread thread) {
        if (thread != null && thread != Thread.currentThread()) thread.interrupt();
    }

    private static void closeSocket(Socket socket) {
        if (socket == null) return;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}

package server.network;

import protocol.json.MessageCodec;
import protocol.json.ProtocolDecodingException;
import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;
import protocol.transport.FrameException;
import protocol.transport.MessageFrameReader;
import protocol.transport.MessageFrameWriter;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

public final class ClientConnection implements AutoCloseable {
    private final ConnectionInfo info;
    private final Socket socket;
    private final MessageCodec codec;
    private final MessageFrameReader reader;
    private final MessageFrameWriter writer;
    private final ServerMessageHandler handler;
    private final BiConsumer<ClientConnection, ConnectionTermination> terminationHandler;
    private final AtomicBoolean open = new AtomicBoolean(true);
    private final AtomicBoolean started = new AtomicBoolean();
    private final AtomicBoolean terminated = new AtomicBoolean();
    private final AtomicReference<ConnectionCloseReason> requestedCloseReason = new AtomicReference<>();
    private final CountDownLatch termination = new CountDownLatch(1);

    ClientConnection(
            ConnectionInfo info,
            Socket socket,
            int maximumFrameBytes,
            MessageCodec codec,
            ServerMessageHandler handler,
            BiConsumer<ClientConnection, ConnectionTermination> terminationHandler
    ) throws IOException {
        this.info = Objects.requireNonNull(info, "info");
        this.socket = Objects.requireNonNull(socket, "socket");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.handler = Objects.requireNonNull(handler, "handler");
        this.terminationHandler = Objects.requireNonNull(terminationHandler, "terminationHandler");
        reader = new MessageFrameReader(new BufferedInputStream(socket.getInputStream()), maximumFrameBytes);
        writer = new MessageFrameWriter(new BufferedOutputStream(socket.getOutputStream()), maximumFrameBytes);
    }

    void start() {
        if (!started.compareAndSet(false, true)) throw new IllegalStateException("connection already started");
        if (!open.get()) {
            terminate(closeReason(ConnectionCloseReason.LOCAL_CLOSED), "Connection closed before start");
            return;
        }
        Thread thread = new Thread(this::readLoop, "tcp-client-" + info.id());
        thread.start();
    }

    public ConnectionInfo info() {
        return info;
    }

    public boolean isOpen() {
        return open.get() && !socket.isClosed();
    }

    public void send(MessageEnvelope<? extends ProtocolMessage> message) throws IOException {
        if (!isOpen()) throw new SocketException("connection is closed");
        writer.write(codec.encode(Objects.requireNonNull(message, "message")));
    }

    public boolean awaitTermination(Duration timeout) throws InterruptedException {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative()) throw new IllegalArgumentException("timeout cannot be negative");
        return termination.await(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    @Override
    public void close() {
        requestClose(ConnectionCloseReason.LOCAL_CLOSED);
    }

    void closeFromServer() {
        requestClose(ConnectionCloseReason.SERVER_SHUTDOWN);
    }

    private void readLoop() {
        ConnectionCloseReason reason = ConnectionCloseReason.REMOTE_CLOSED;
        String detail = "Remote endpoint closed the connection";
        try {
            while (open.get()) {
                Optional<String> frame = reader.read();
                if (frame.isEmpty()) break;
                MessageEnvelope<? extends ProtocolMessage> message;
                try {
                    message = codec.decode(frame.orElseThrow());
                } catch (ProtocolDecodingException exception) {
                    reason = ConnectionCloseReason.PROTOCOL_ERROR;
                    detail = exception.code() + ": " + exception.getMessage();
                    break;
                }
                handler.handle(this, message);
            }
        } catch (SocketTimeoutException exception) {
            reason = ConnectionCloseReason.READ_TIMEOUT;
            detail = exception.getMessage();
        } catch (FrameException exception) {
            reason = ConnectionCloseReason.FRAME_ERROR;
            detail = exception.code() + ": " + exception.getMessage();
        } catch (IOException exception) {
            reason = ConnectionCloseReason.IO_ERROR;
            detail = exception.getMessage();
        } catch (Exception exception) {
            reason = ConnectionCloseReason.HANDLER_ERROR;
            detail = exception.getClass().getSimpleName() + ": " + exception.getMessage();
        } finally {
            terminate(closeReason(reason), detail);
        }
    }

    private void requestClose(ConnectionCloseReason reason) {
        requestedCloseReason.compareAndSet(null, Objects.requireNonNull(reason, "reason"));
        open.set(false);
        try {
            socket.close();
        } catch (IOException ignored) {
        }
        if (!started.get()) terminate(reason, "Connection closed before its reader started");
    }

    private ConnectionCloseReason closeReason(ConnectionCloseReason fallback) {
        return Objects.requireNonNullElse(requestedCloseReason.get(), fallback);
    }

    private void terminate(ConnectionCloseReason reason, String detail) {
        if (!terminated.compareAndSet(false, true)) return;
        open.set(false);
        try {
            socket.close();
        } catch (IOException ignored) {
        }
        try {
            terminationHandler.accept(this, new ConnectionTermination(reason, detail));
        } catch (RuntimeException ignored) {
        } finally {
            termination.countDown();
        }
    }
}

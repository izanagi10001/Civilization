package client.network;

import protocol.json.MessageCodec;
import protocol.json.ProtocolDecodingException;
import protocol.message.MessageEnvelope;
import protocol.message.MessageKind;
import protocol.message.ProtocolMessage;
import protocol.transport.FrameException;
import protocol.transport.MessageFrameReader;

import java.io.IOException;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

final class ClientInboundReader implements Runnable {
    private final MessageFrameReader reader;
    private final MessageCodec codec;
    private final ClientInboundMessageListener listener;
    private final BooleanSupplier connectionActive;
    private final BiConsumer<ClientFailureCode, String> failureHandler;
    private final Runnable completionHandler;

    ClientInboundReader(
            MessageFrameReader reader,
            MessageCodec codec,
            ClientInboundMessageListener listener,
            BooleanSupplier connectionActive,
            BiConsumer<ClientFailureCode, String> failureHandler,
            Runnable completionHandler
    ) {
        this.reader = Objects.requireNonNull(reader, "reader");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.listener = Objects.requireNonNull(listener, "listener");
        this.connectionActive = Objects.requireNonNull(connectionActive, "connectionActive");
        this.failureHandler = Objects.requireNonNull(failureHandler, "failureHandler");
        this.completionHandler = Objects.requireNonNull(completionHandler, "completionHandler");
    }

    @Override
    public void run() {
        try {
            while (connectionActive.getAsBoolean()) {
                var frame = reader.read();
                if (frame.isEmpty()) {
                    failIfActive(ClientFailureCode.REMOTE_CLOSED,
                            "Remote endpoint closed the connection");
                    return;
                }
                MessageEnvelope<? extends ProtocolMessage> message;
                try {
                    message = codec.decode(frame.orElseThrow());
                } catch (ProtocolDecodingException exception) {
                    failIfActive(ClientFailureCode.DECODE_FAILED,
                            exception.code() + ": " + exception.getMessage());
                    return;
                }
                if (message.kind() == MessageKind.REQUEST) {
                    failIfActive(ClientFailureCode.UNEXPECTED_MESSAGE,
                            "Client cannot accept server request: " + message.type());
                    return;
                }
                if (!connectionActive.getAsBoolean()) return;
                notifySafely(message);
            }
        } catch (FrameException exception) {
            failIfActive(ClientFailureCode.FRAME_FAILED,
                    exception.code() + ": " + exception.getMessage());
        } catch (IOException exception) {
            failIfActive(ClientFailureCode.READ_FAILED, describe(exception));
        } catch (RuntimeException exception) {
            failIfActive(ClientFailureCode.WORKER_FAILED, describe(exception));
        } finally {
            completionHandler.run();
        }
    }

    private void failIfActive(ClientFailureCode code, String detail) {
        if (connectionActive.getAsBoolean()) failureHandler.accept(code, detail);
    }

    private void notifySafely(MessageEnvelope<? extends ProtocolMessage> message) {
        try {
            listener.onMessage(message);
        } catch (RuntimeException ignored) {
        }
    }

    private static String describe(Throwable failure) {
        String detail = Objects.requireNonNullElse(failure.getMessage(), "no detail");
        return failure.getClass().getSimpleName() + ": " + detail;
    }
}

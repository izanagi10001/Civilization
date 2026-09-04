package protocol.transport;

import protocol.json.MessageCodec;
import protocol.json.ProtocolDecodingException;
import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;
import protocol.message.RealtimeMessage;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class RealtimeDatagramCodec {
    private final MessageCodec messageCodec;
    private final int maximumPayloadBytes;

    public RealtimeDatagramCodec(int maximumPayloadBytes) {
        this(new MessageCodec(), maximumPayloadBytes);
    }

    public RealtimeDatagramCodec(MessageCodec messageCodec, int maximumPayloadBytes) {
        this.messageCodec = Objects.requireNonNull(messageCodec, "messageCodec");
        if (maximumPayloadBytes < 1) {
            throw new IllegalArgumentException("maximumPayloadBytes must be positive");
        }
        this.maximumPayloadBytes = maximumPayloadBytes;
    }

    public byte[] encode(MessageEnvelope<? extends RealtimeMessage> message)
            throws DatagramPayloadException {
        byte[] payload = messageCodec.encode(Objects.requireNonNull(message, "message"))
                .getBytes(StandardCharsets.UTF_8);
        if (payload.length > maximumPayloadBytes) {
            throw new DatagramPayloadException(DatagramErrorCode.PAYLOAD_TOO_LARGE,
                    "Datagram payload exceeds " + maximumPayloadBytes + " bytes");
        }
        return payload;
    }

    public MessageEnvelope<? extends RealtimeMessage> decode(byte[] payload, int length)
            throws DatagramPayloadException {
        Objects.requireNonNull(payload, "payload");
        if (length < 1) {
            throw new DatagramPayloadException(DatagramErrorCode.EMPTY_PAYLOAD,
                    "Datagram payload cannot be empty");
        }
        if (length > payload.length) {
            throw new IllegalArgumentException("length exceeds payload capacity");
        }
        if (length > maximumPayloadBytes) {
            throw new DatagramPayloadException(DatagramErrorCode.PAYLOAD_TOO_LARGE,
                    "Datagram payload exceeds " + maximumPayloadBytes + " bytes");
        }
        String json = decodeUtf8(payload, length);
        MessageEnvelope<? extends ProtocolMessage> decoded;
        try {
            decoded = messageCodec.decode(json);
        } catch (ProtocolDecodingException exception) {
            throw new DatagramPayloadException(DatagramErrorCode.INVALID_PROTOCOL,
                    exception.code() + ": " + exception.getMessage(), exception);
        }
        if (!(decoded.payload() instanceof RealtimeMessage realtime)) {
            throw new DatagramPayloadException(DatagramErrorCode.NON_REALTIME_PAYLOAD,
                    "Only non-critical realtime messages are allowed over UDP");
        }
        return new MessageEnvelope<>(decoded.protocolVersion(), decoded.messageId(), decoded.correlationId(),
                decoded.createdAt(), decoded.kind(), decoded.type(), realtime);
    }

    private String decodeUtf8(byte[] payload, int length) throws DatagramPayloadException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(payload, 0, length))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new DatagramPayloadException(DatagramErrorCode.MALFORMED_UTF8,
                    "Datagram payload is not valid UTF-8", exception);
        }
    }
}

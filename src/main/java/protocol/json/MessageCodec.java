package protocol.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import protocol.ProtocolVersion;
import protocol.message.MessageEnvelope;
import protocol.message.MessageId;
import protocol.message.MessageKind;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class MessageCodec {
    private static final Set<String> ENVELOPE_FIELDS = Set.of(
            "protocolVersion", "messageId", "correlationId", "createdAt", "kind", "type", "payload"
    );
    private static final Set<String> NON_NULL_ENVELOPE_FIELDS = Set.of(
            "protocolVersion", "messageId", "createdAt", "kind", "type", "payload"
    );

    private final Gson gson;

    public MessageCodec() {
        gson = new GsonBuilder()
                .serializeNulls()
                .disableHtmlEscaping()
                .registerTypeAdapter(Instant.class, new InstantTypeAdapter().nullSafe())
                .registerTypeAdapter(MessageId.class, new MessageIdTypeAdapter().nullSafe())
                .create();
    }

    public String encode(MessageEnvelope<? extends ProtocolMessage> message) {
        return gson.toJson(Objects.requireNonNull(message, "message"));
    }

    public MessageEnvelope<? extends ProtocolMessage> decode(String json) throws ProtocolDecodingException {
        JsonObject root = parseRoot(json);
        validateEnvelopeFields(root);
        int protocolVersion = readVersion(root);
        MessageKind kind = readKind(root);
        MessageType type = readType(root);
        if (type.kind() != kind) {
            throw error(ProtocolErrorCode.KIND_TYPE_MISMATCH,
                    "Message kind " + kind + " does not match type " + type);
        }
        ProtocolMessage payload = readPayload(root, type);
        try {
            MessageId messageId = gson.fromJson(root.get("messageId"), MessageId.class);
            MessageId correlationId = root.has("correlationId") && !root.get("correlationId").isJsonNull()
                    ? gson.fromJson(root.get("correlationId"), MessageId.class)
                    : null;
            Instant createdAt = gson.fromJson(root.get("createdAt"), Instant.class);
            return new MessageEnvelope<>(protocolVersion, messageId, correlationId, createdAt, kind, type, payload);
        } catch (JsonParseException | IllegalArgumentException | NullPointerException exception) {
            throw error(ProtocolErrorCode.INVALID_ENVELOPE, "Invalid message envelope", exception);
        }
    }

    public <T extends ProtocolMessage> MessageEnvelope<T> decode(String json, Class<T> expectedPayload)
            throws ProtocolDecodingException {
        Objects.requireNonNull(expectedPayload, "expectedPayload");
        MessageEnvelope<? extends ProtocolMessage> decoded = decode(json);
        if (!expectedPayload.isInstance(decoded.payload())) {
            throw error(ProtocolErrorCode.PAYLOAD_TYPE_MISMATCH,
                    "Expected payload " + expectedPayload.getSimpleName() + " but received "
                            + decoded.payload().getClass().getSimpleName());
        }
        return cast(decoded, expectedPayload);
    }

    private JsonObject parseRoot(String json) throws ProtocolDecodingException {
        if (json == null || json.isBlank()) {
            throw error(ProtocolErrorCode.EMPTY_MESSAGE, "Message JSON cannot be blank");
        }
        try {
            JsonElement element = JsonParser.parseString(json);
            if (!element.isJsonObject()) {
                throw error(ProtocolErrorCode.INVALID_ENVELOPE, "Message JSON must be an object");
            }
            return element.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException exception) {
            throw error(ProtocolErrorCode.MALFORMED_JSON, "Malformed message JSON", exception);
        }
    }

    private void validateEnvelopeFields(JsonObject root) throws ProtocolDecodingException {
        Set<String> actual = root.keySet();
        Set<String> unknown = new HashSet<>(actual);
        unknown.removeAll(ENVELOPE_FIELDS);
        if (!unknown.isEmpty()) {
            throw error(ProtocolErrorCode.INVALID_ENVELOPE, "Unknown envelope fields: " + unknown);
        }
        Set<String> missing = new HashSet<>(ENVELOPE_FIELDS);
        missing.removeAll(actual);
        if (!missing.isEmpty()) {
            throw error(ProtocolErrorCode.INVALID_ENVELOPE, "Missing envelope fields: " + missing);
        }
        for (String field : NON_NULL_ENVELOPE_FIELDS) {
            if (root.get(field).isJsonNull()) {
                throw error(ProtocolErrorCode.INVALID_ENVELOPE, "Envelope field cannot be null: " + field);
            }
        }
    }

    private int readVersion(JsonObject root) throws ProtocolDecodingException {
        int version;
        try {
            JsonElement element = root.get("protocolVersion");
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
                throw new NumberFormatException("protocolVersion is not numeric");
            }
            BigDecimal numericVersion = element.getAsBigDecimal();
            version = numericVersion.toBigIntegerExact().intValueExact();
        } catch (RuntimeException exception) {
            throw error(ProtocolErrorCode.INVALID_ENVELOPE, "protocolVersion must be an integer", exception);
        }
        if (!ProtocolVersion.supports(version)) {
            throw error(ProtocolErrorCode.UNSUPPORTED_VERSION, "Unsupported protocol version: " + version);
        }
        return version;
    }

    private MessageKind readKind(JsonObject root) throws ProtocolDecodingException {
        try {
            return MessageKind.valueOf(root.get("kind").getAsString());
        } catch (RuntimeException exception) {
            throw error(ProtocolErrorCode.UNKNOWN_MESSAGE_KIND, "Unknown message kind", exception);
        }
    }

    private MessageType readType(JsonObject root) throws ProtocolDecodingException {
        try {
            return MessageType.valueOf(root.get("type").getAsString());
        } catch (RuntimeException exception) {
            throw error(ProtocolErrorCode.UNKNOWN_MESSAGE_TYPE, "Unknown message type", exception);
        }
    }

    private ProtocolMessage readPayload(JsonObject root, MessageType type) throws ProtocolDecodingException {
        JsonElement payloadElement = root.get("payload");
        if (!payloadElement.isJsonObject()) {
            throw error(ProtocolErrorCode.INVALID_PAYLOAD, "Message payload must be an object");
        }
        Set<String> expectedFields = Arrays.stream(type.payloadType().getRecordComponents())
                .map(RecordComponent::getName)
                .collect(Collectors.toUnmodifiableSet());
        Set<String> actualFields = payloadElement.getAsJsonObject().keySet();
        if (!actualFields.equals(expectedFields)) {
            throw error(ProtocolErrorCode.INVALID_PAYLOAD,
                    "Payload fields must be exactly " + expectedFields);
        }
        try {
            return gson.fromJson(payloadElement, type.payloadType());
        } catch (JsonParseException | IllegalArgumentException | NullPointerException exception) {
            throw error(ProtocolErrorCode.INVALID_PAYLOAD, "Invalid payload for type " + type, exception);
        }
    }

    private static ProtocolDecodingException error(ProtocolErrorCode code, String message) {
        return new ProtocolDecodingException(code, message);
    }

    private static ProtocolDecodingException error(ProtocolErrorCode code, String message, Throwable cause) {
        return new ProtocolDecodingException(code, message, cause);
    }

    private static <T extends ProtocolMessage> MessageEnvelope<T> cast(
            MessageEnvelope<? extends ProtocolMessage> envelope,
            Class<T> expectedPayload
    ) {
        return new MessageEnvelope<>(envelope.protocolVersion(), envelope.messageId(), envelope.correlationId(),
                envelope.createdAt(), envelope.kind(), envelope.type(), expectedPayload.cast(envelope.payload()));
    }
}

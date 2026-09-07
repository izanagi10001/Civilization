package protocol.transport;

public enum DatagramErrorCode {
    EMPTY_PAYLOAD,
    PAYLOAD_TOO_LARGE,
    MALFORMED_UTF8,
    INVALID_PROTOCOL,
    NON_REALTIME_PAYLOAD
}

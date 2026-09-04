package protocol.transport;

public enum FrameErrorCode {
    INVALID_LENGTH,
    FRAME_TOO_LARGE,
    TRUNCATED_HEADER,
    TRUNCATED_PAYLOAD,
    MALFORMED_UTF8
}

package client.network;

public enum ClientFailureCode {
    CONNECT_FAILED,
    WRITE_FAILED,
    READ_FAILED,
    FRAME_FAILED,
    DECODE_FAILED,
    REMOTE_CLOSED,
    UNEXPECTED_MESSAGE,
    WORKER_FAILED
}

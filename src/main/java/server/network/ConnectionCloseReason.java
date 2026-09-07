package server.network;

public enum ConnectionCloseReason {
    REMOTE_CLOSED,
    LOCAL_CLOSED,
    SERVER_SHUTDOWN,
    READ_TIMEOUT,
    FRAME_ERROR,
    PROTOCOL_ERROR,
    HANDLER_ERROR,
    IO_ERROR
}

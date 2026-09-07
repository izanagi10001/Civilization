package client.network;

public enum ClientConnectionState {
    NEW,
    CONNECTING,
    CONNECTED,
    CLOSING,
    CLOSED,
    FAILED
}

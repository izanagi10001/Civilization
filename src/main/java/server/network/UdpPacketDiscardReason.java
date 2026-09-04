package server.network;

public enum UdpPacketDiscardReason {
    OVERSIZED,
    MALFORMED,
    UNEXPECTED_TYPE,
    UNREGISTERED_PEER
}

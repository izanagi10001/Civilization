package protocol.message;

public sealed interface RealtimeMessage extends ProtocolMessage permits PingRequest, PongResponse,
        HeartbeatSignal, HeartbeatAcknowledgement, CursorUpdateSignal, CursorPositionBroadcast {
}

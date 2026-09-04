package protocol.message;

public sealed interface ProtocolMessage permits ActionRequest, ActionResponse, ErrorResponse,
        StateUpdateBroadcast, RealtimeMessage {
}

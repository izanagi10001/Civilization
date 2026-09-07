package protocol.message;

public sealed interface ProtocolMessage permits ActionRequest, ActionResponse, ErrorResponse,
        StateUpdateBroadcast, LobbyMessage, RealtimeMessage, SessionResumeRequest,
        SessionResumeResponse, ChatSendRequest, ChatSendResponse, ChatMessageBroadcast,
        BattleReportBroadcast {
}

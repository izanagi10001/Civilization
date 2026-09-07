package protocol.message;

public sealed interface LobbyMessage extends ProtocolMessage permits LobbyCreateRequest,
        LobbyJoinRequest, LobbyLeaveRequest, LobbyReadyRequest, LobbyMapSelectionRequest,
        LobbyStartRequest, LobbyCommandResponse, LobbyStateBroadcast {
}

package view.multiplayer;

import client.lobby.LobbyViewState;
import client.state.ClientState;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.MessageId;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendResponse;
import protocol.message.SessionResumeResponse;
import protocol.message.BattleReportBroadcast;

import java.util.Optional;

public interface MultiplayerMessageListener {
    default void onStateChanged(ClientState state) {
    }

    default void onActionResponse(ActionResponse response, Optional<MessageId> correlation) {
    }

    default void onLobbyStateChanged(LobbyViewState state) {
    }

    default void onLobbyCommandResponse(LobbyCommandResponse response, Optional<MessageId> correlation) {
    }

    default void onSessionResumeResponse(SessionResumeResponse response, Optional<MessageId> correlation) {
    }

    default void onChatSendResponse(ChatSendResponse response, Optional<MessageId> correlation) {
    }

    default void onChatMessage(ChatMessageBroadcast message) {
    }

    default void onBattleReport(BattleReportBroadcast report) {
    }

    default void onError(ErrorResponse error, Optional<MessageId> correlation) {
    }

    static MultiplayerMessageListener noop() {
        return new MultiplayerMessageListener() {
        };
    }
}

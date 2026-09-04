package view.multiplayer;

import client.lobby.LobbyViewState;
import client.state.ClientState;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.MessageId;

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

    default void onError(ErrorResponse error, Optional<MessageId> correlation) {
    }

    static MultiplayerMessageListener noop() {
        return new MultiplayerMessageListener() {
        };
    }
}

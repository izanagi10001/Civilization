package view.multiplayer;

import client.lobby.LobbyStateStore;
import client.lobby.LobbyViewState;
import client.network.ClientInboundMessageListener;
import client.state.ClientState;
import client.state.ClientStateStore;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;
import protocol.message.StateUpdateBroadcast;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendResponse;
import protocol.message.SessionResumeResponse;
import protocol.message.BattleReportBroadcast;

import javax.swing.SwingUtilities;
import java.util.Objects;

public final class SwingInboundMessageDispatcher implements ClientInboundMessageListener {
    private final ClientStateStore stateStore;
    private final LobbyStateStore lobbyStateStore;
    private final MultiplayerMessageListener listener;

    public SwingInboundMessageDispatcher(ClientStateStore stateStore, MultiplayerMessageListener listener) {
        this(stateStore, new LobbyStateStore(), listener);
    }

    public SwingInboundMessageDispatcher(
            ClientStateStore stateStore,
            LobbyStateStore lobbyStateStore,
            MultiplayerMessageListener listener
    ) {
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore");
        this.lobbyStateStore = Objects.requireNonNull(lobbyStateStore, "lobbyStateStore");
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    @Override
    public void onMessage(MessageEnvelope<? extends ProtocolMessage> message) {
        MessageEnvelope<? extends ProtocolMessage> event = Objects.requireNonNull(message, "message");
        SwingUtilities.invokeLater(() -> dispatch(event));
    }

    private void dispatch(MessageEnvelope<? extends ProtocolMessage> message) {
        ProtocolMessage payload = message.payload();
        if (payload instanceof StateUpdateBroadcast update) {
            if (!stateStore.apply(update)) return;
            ClientState state = stateStore.current().orElseThrow();
            notifySafely(() -> listener.onStateChanged(state));
            return;
        }
        if (payload instanceof ActionResponse response) {
            notifySafely(() -> listener.onActionResponse(response, message.correlation()));
            return;
        }
        if (payload instanceof LobbyCommandResponse response) {
            lobbyStateStore.apply(response);
            notifySafely(() -> listener.onLobbyCommandResponse(response, message.correlation()));
            return;
        }
        if (payload instanceof LobbyStateBroadcast update) {
            if (!lobbyStateStore.apply(update)) return;
            LobbyViewState state = lobbyStateStore.current().orElseThrow();
            notifySafely(() -> listener.onLobbyStateChanged(state));
            return;
        }
        if (payload instanceof SessionResumeResponse response) {
            notifySafely(() -> listener.onSessionResumeResponse(response, message.correlation()));
            return;
        }
        if (payload instanceof ChatSendResponse response) {
            notifySafely(() -> listener.onChatSendResponse(response, message.correlation()));
            return;
        }
        if (payload instanceof ChatMessageBroadcast chat) {
            notifySafely(() -> listener.onChatMessage(chat));
            return;
        }
        if (payload instanceof BattleReportBroadcast report) {
            notifySafely(() -> listener.onBattleReport(report));
            return;
        }
        if (payload instanceof ErrorResponse error) {
            notifySafely(() -> listener.onError(error, message.correlation()));
        }
    }

    private static void notifySafely(Runnable notification) {
        try {
            notification.run();
        } catch (RuntimeException ignored) {
        }
    }
}

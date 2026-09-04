package view.multiplayer;

import client.network.ClientInboundMessageListener;
import client.state.ClientState;
import client.state.ClientStateStore;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;
import protocol.message.StateUpdateBroadcast;

import javax.swing.SwingUtilities;
import java.util.Objects;

public final class SwingInboundMessageDispatcher implements ClientInboundMessageListener {
    private final ClientStateStore stateStore;
    private final MultiplayerMessageListener listener;

    public SwingInboundMessageDispatcher(ClientStateStore stateStore, MultiplayerMessageListener listener) {
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore");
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

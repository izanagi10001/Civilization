package client.network;

import protocol.message.MessageId;

public interface ClientNetworkEventListener {
    default void onStateChanged(ClientConnectionState previous, ClientConnectionState current) {
    }

    default void onMessageSent(MessageId messageId) {
    }

    default void onFailure(ClientNetworkFailure failure) {
    }

    static ClientNetworkEventListener noop() {
        return new ClientNetworkEventListener() {
        };
    }
}

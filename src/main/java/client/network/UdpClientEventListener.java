package client.network;

import protocol.message.MessageEnvelope;
import protocol.message.RealtimeMessage;

public interface UdpClientEventListener {
    default void onStateChanged(UdpClientState previous, UdpClientState current) {
    }

    default void onMessage(MessageEnvelope<? extends RealtimeMessage> message) {
    }

    default void onRoundTripMeasured(PingRoundTrip roundTrip) {
    }

    default void onDatagramDiscarded(UdpClientDiscard discard) {
    }

    default void onFailure(UdpClientFailure failure) {
    }

    static UdpClientEventListener noop() {
        return new UdpClientEventListener() {
        };
    }
}

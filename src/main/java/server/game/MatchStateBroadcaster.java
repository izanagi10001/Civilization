package server.game;

import model.entity.OwnerId;
import protocol.message.ActionRequest;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.StateUpdateBroadcast;
import protocol.message.BattleReportBroadcast;
import server.identity.ConnectionIdentityRegistry;
import server.network.OutboundMessage;
import server.visibility.MatchStateProjector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MatchStateBroadcaster {
    private final ConnectionIdentityRegistry identities;
    private final MessageFactory messages;
    private final MatchStateProjector projector;

    public MatchStateBroadcaster(ConnectionIdentityRegistry identities) {
        this(identities, new MessageFactory(), new MatchStateProjector());
    }

    public MatchStateBroadcaster(
            ConnectionIdentityRegistry identities,
            MessageFactory messages,
            MatchStateProjector projector
    ) {
        this.identities = Objects.requireNonNull(identities, "identities");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.projector = Objects.requireNonNull(projector, "projector");
    }

    public List<OutboundMessage> initialState(AuthoritativeMatchState match) {
        return broadcast(match, "MATCH_STARTED", null);
    }

    public List<OutboundMessage> afterAction(
            AuthoritativeMatchState match,
            String reason,
            MessageEnvelope<ActionRequest> cause
    ) {
        return broadcast(match, reason, Objects.requireNonNull(cause, "cause"));
    }

    public List<OutboundMessage> stateChange(AuthoritativeMatchState match, String reason) {
        return broadcast(match, reason, null);
    }

    public List<OutboundMessage> battleReport(OwnerId playerId, BattleReportBroadcast report) {
        Objects.requireNonNull(report, "report");
        return identities.connectionFor(Objects.requireNonNull(playerId, "playerId"))
                .map(connection -> new OutboundMessage(connection, messages.battleReport(report)))
                .map(List::of).orElseGet(List::of);
    }

    public List<OutboundMessage> forPlayer(
            AuthoritativeMatchState match,
            OwnerId playerId,
            String reason,
            MessageEnvelope<ActionRequest> cause
    ) {
        StateUpdateBroadcast payload = projector.project(match, playerId, match.revision(), reason);
        return identities.connectionFor(playerId)
                .map(connection -> new OutboundMessage(connection,
                        cause == null ? messages.stateUpdate(payload) : messages.stateUpdate(cause, payload)))
                .map(List::of)
                .orElseGet(List::of);
    }

    private List<OutboundMessage> broadcast(
            AuthoritativeMatchState match,
            String reason,
            MessageEnvelope<ActionRequest> cause
    ) {
        List<OutboundMessage> outbound = new ArrayList<>();
        for (MatchPlayer player : match.players()) {
            if (!player.connected()) continue;
            outbound.addAll(forPlayer(match, player.playerId(), reason, cause));
        }
        return List.copyOf(outbound);
    }
}

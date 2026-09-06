package server.game;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.diplomacy.AllianceRequestId;
import server.diplomacy.PlayerRelationStatus;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;
import server.persistence.MatchSaveCodec;

import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiplomacyActionTest {
    @Test
    void requestAcceptAndBreakAllianceAreValidatedPersistedAndBroadcast() {
        Fixture fixture = new Fixture();
        fixture.activate();

        var requested = fixture.send(fixture.hostConnection, MatchActions.REQUEST_ALLIANCE,
                Map.of("targetPlayerId", fixture.guest.toString()));

        assertTrue(requested.result().accepted());
        assertEquals(2, requested.revision());
        assertEquals(3, fixture.outbound.size());
        ActionResponse response = (ActionResponse) fixture.outbound.get(0).message().payload();
        String requestId = response.result().get("allianceRequestId");
        assertTrue(fixture.saved().allianceRequest(AllianceRequestId.parse(requestId)).isPresent());
        fixture.outbound.clear();

        var wrongRecipient = fixture.send(fixture.hostConnection, MatchActions.ACCEPT_ALLIANCE,
                Map.of("allianceRequestId", requestId));

        assertFalse(wrongRecipient.result().accepted());
        assertEquals("ACTION_NOT_PERMITTED",
                ((ErrorResponse) fixture.outbound.get(0).message().payload()).code());
        assertEquals(2, fixture.match.revision());
        fixture.outbound.clear();

        assertTrue(fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of())
                .result().accepted());
        fixture.outbound.clear();

        var accepted = fixture.send(fixture.guestConnection, MatchActions.ACCEPT_ALLIANCE,
                Map.of("allianceRequestId", requestId));

        assertTrue(accepted.result().accepted());
        assertEquals(4, accepted.revision());
        assertEquals(3, fixture.outbound.size());
        assertTrue(fixture.saved().areAllied(fixture.host, fixture.guest));
        fixture.outbound.clear();

        var brokenOutsideTurn = fixture.send(fixture.hostConnection, MatchActions.BREAK_ALLIANCE,
                Map.of("targetPlayerId", fixture.guest.toString()));

        assertTrue(brokenOutsideTurn.result().accepted());
        assertEquals(5, brokenOutsideTurn.revision());
        assertEquals(PlayerRelationStatus.NEUTRAL,
                fixture.saved().relation(fixture.host, fixture.guest));
    }

    @Test
    void duplicateAndUnknownAllianceRequestsAreRejectedWithoutMutation() {
        Fixture fixture = new Fixture();
        fixture.activate();
        assertTrue(fixture.send(fixture.hostConnection, MatchActions.REQUEST_ALLIANCE,
                Map.of("targetPlayerId", fixture.guest.toString())).result().accepted());
        fixture.outbound.clear();

        var duplicate = fixture.send(fixture.hostConnection, MatchActions.REQUEST_ALLIANCE,
                Map.of("targetPlayerId", fixture.guest.toString()));

        assertFalse(duplicate.result().accepted());
        assertEquals("ACTION_NOT_PERMITTED",
                ((ErrorResponse) fixture.outbound.get(0).message().payload()).code());
        assertEquals(2, fixture.match.revision());
        fixture.outbound.clear();

        var missing = fixture.send(fixture.hostConnection, MatchActions.REJECT_ALLIANCE,
                Map.of("allianceRequestId", AllianceRequestId.create().toString()));

        assertFalse(missing.result().accepted());
        assertEquals("ENTITY_NOT_FOUND",
                ((ErrorResponse) fixture.outbound.get(0).message().payload()).code());
        assertEquals(2, fixture.match.revision());
    }

    private static final class Fixture {
        private final AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        private final OwnerId host = state.players().get(0).playerId();
        private final OwnerId guest = state.players().get(1).playerId();
        private final ConnectionId hostConnection = ConnectionId.create();
        private final ConnectionId guestConnection = ConnectionId.create();
        private final ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        private final CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        private final InMemoryMatchSaveStore saves = new InMemoryMatchSaveStore();
        private final MessageFactory messages = new MessageFactory();
        private final OnlineMatch match;

        private Fixture() {
            identities.authenticate(hostConnection, host);
            identities.authenticate(guestConnection, guest);
            match = new OnlineMatch(state, identities, sent -> {
                outbound.addAll(sent);
                return DispatchReport.complete(sent.size());
            }, saves);
        }

        private void activate() {
            assertTrue(match.activate().successful());
            outbound.clear();
        }

        private server.concurrent.CommandExecution<server.action.ActionDecision> send(
                ConnectionId connection,
                String action,
                Map<String, String> arguments
        ) {
            return match.handle(connection, messages.actionRequest(new ActionRequest(action, arguments)));
        }

        private AuthoritativeMatchState saved() {
            return new MatchSaveCodec().decode(saves.load(match.id()).orElseThrow());
        }
    }
}

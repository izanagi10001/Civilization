package server.game;

import model.entity.OwnerId;
import model.resources.ResourceType;
import model.resources.Treasury;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;
import server.persistence.MatchSaveCodec;
import server.trade.TradeOfferId;

import java.util.Map;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTradeActionTest {
    @Test
    void acceptedTradeReservesPersistsAndTransfersEveryResourceExactlyOnce() {
        Fixture fixture = new Fixture();
        fixture.activate();

        var created = fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(10, ResourceType.WOOD, 5, ResourceType.FOOD));

        assertTrue(created.result().accepted());
        assertEquals(2, created.revision());
        assertEquals(3, fixture.outbound.size());
        ActionResponse response = (ActionResponse) fixture.outbound.get(0).message().payload();
        String offerId = response.result().get("tradeOfferId");
        AuthoritativeMatchState pending = fixture.saved();
        assertEquals(40, fixture.treasury(pending, fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(10, fixture.treasury(pending, fixture.host).getReservedAmount(ResourceType.WOOD));
        assertTrue(pending.tradeOffer(TradeOfferId.parse(offerId)).isPresent());
        fixture.outbound.clear();

        assertTrue(fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of())
                .result().accepted());
        fixture.outbound.clear();
        AuthoritativeMatchState beforeAccept = fixture.match.snapshotCopy().value();
        int hostWood = fixture.treasury(beforeAccept, fixture.host).getAmount(ResourceType.WOOD);
        int hostFood = fixture.treasury(beforeAccept, fixture.host).getAmount(ResourceType.FOOD);
        int guestWood = fixture.treasury(beforeAccept, fixture.guest).getAmount(ResourceType.WOOD);
        int guestFood = fixture.treasury(beforeAccept, fixture.guest).getAmount(ResourceType.FOOD);

        var accepted = fixture.send(fixture.guestConnection, MatchActions.ACCEPT_TRADE_OFFER,
                Map.of("tradeOfferId", offerId));

        assertTrue(accepted.result().accepted());
        assertEquals(4, accepted.revision());
        assertEquals(3, fixture.outbound.size());
        AuthoritativeMatchState settled = fixture.saved();
        assertEquals(hostWood, fixture.treasury(settled, fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(hostFood + 5, fixture.treasury(settled, fixture.host).getAmount(ResourceType.FOOD));
        assertEquals(guestWood + 10, fixture.treasury(settled, fixture.guest).getAmount(ResourceType.WOOD));
        assertEquals(guestFood - 5, fixture.treasury(settled, fixture.guest).getAmount(ResourceType.FOOD));
        assertEquals(0, fixture.treasury(settled, fixture.host).getReservedAmount(ResourceType.WOOD));
        assertTrue(settled.tradeOffer(TradeOfferId.parse(offerId)).isEmpty());
    }

    @Test
    void insufficientResourcesRejectCreationAndAcceptanceWithoutPartialMutation() {
        Fixture fixture = new Fixture();
        fixture.activate();

        var unavailableOffer = fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(51, ResourceType.WOOD, 1, ResourceType.FOOD));

        assertFalse(unavailableOffer.result().accepted());
        assertEquals("INSUFFICIENT_RESOURCES", fixture.errorCode());
        assertEquals(1, fixture.match.revision());
        assertEquals(50, fixture.treasury(fixture.match.snapshotCopy().value(), fixture.host)
                .getAmount(ResourceType.WOOD));
        fixture.outbound.clear();

        var created = fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(5, ResourceType.WOOD, 1, ResourceType.IRON));
        String offerId = ((ActionResponse) fixture.outbound.get(0).message().payload())
                .result().get("tradeOfferId");
        assertTrue(created.result().accepted());
        fixture.outbound.clear();
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        fixture.outbound.clear();

        var rejected = fixture.send(fixture.guestConnection, MatchActions.ACCEPT_TRADE_OFFER,
                Map.of("tradeOfferId", offerId));

        assertFalse(rejected.result().accepted());
        assertEquals("INSUFFICIENT_RESOURCES", fixture.errorCode());
        assertEquals(3, fixture.match.revision());
        AuthoritativeMatchState unchanged = fixture.match.snapshotCopy().value();
        assertTrue(unchanged.tradeOffer(TradeOfferId.parse(offerId)).isPresent());
        assertEquals(5, fixture.treasury(unchanged, fixture.host).getReservedAmount(ResourceType.WOOD));
        assertEquals(0, fixture.treasury(unchanged, fixture.guest).getAmount(ResourceType.IRON));
    }

    @Test
    void onlyRecipientCanRejectAndRejectionReleasesTheReservation() {
        Fixture fixture = new Fixture();
        fixture.activate();
        fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(12, ResourceType.WOOD, 4, ResourceType.FOOD));
        String offerId = ((ActionResponse) fixture.outbound.get(0).message().payload())
                .result().get("tradeOfferId");
        fixture.outbound.clear();

        var forgedResponse = fixture.send(fixture.hostConnection, MatchActions.REJECT_TRADE_OFFER,
                Map.of("tradeOfferId", offerId));

        assertFalse(forgedResponse.result().accepted());
        assertEquals("ACTION_NOT_PERMITTED", fixture.errorCode());
        fixture.outbound.clear();
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        fixture.outbound.clear();
        AuthoritativeMatchState beforeReject = fixture.match.snapshotCopy().value();
        int availableWood = fixture.treasury(beforeReject, fixture.host).getAmount(ResourceType.WOOD);
        int reservedWood = fixture.treasury(beforeReject, fixture.host).getReservedAmount(ResourceType.WOOD);

        assertTrue(fixture.send(fixture.guestConnection, MatchActions.REJECT_TRADE_OFFER,
                Map.of("tradeOfferId", offerId)).result().accepted());

        AuthoritativeMatchState state = fixture.saved();
        assertEquals(availableWood + reservedWood,
                fixture.treasury(state, fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(0, fixture.treasury(state, fixture.host).getReservedAmount(ResourceType.WOOD));
        assertTrue(state.tradeOffer(TradeOfferId.parse(offerId)).isEmpty());
    }

    @Test
    void warCancelsPendingTradeAndReturnsEveryReservedResource() {
        Fixture fixture = new Fixture();
        fixture.activate();
        fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(10, ResourceType.WOOD, 5, ResourceType.FOOD));
        String offerId = ((ActionResponse) fixture.outbound.get(0).message().payload())
                .result().get("tradeOfferId");
        fixture.outbound.clear();

        var war = fixture.send(fixture.hostConnection, MatchActions.DECLARE_WAR,
                Map.of("targetPlayerId", fixture.guest.toString()));

        assertTrue(war.result().accepted());
        AuthoritativeMatchState state = fixture.saved();
        assertTrue(state.areEnemies(fixture.host, fixture.guest));
        assertTrue(state.tradeOffer(TradeOfferId.parse(offerId)).isEmpty());
        assertEquals(50, fixture.treasury(state, fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(0, fixture.treasury(state, fixture.host).getReservedAmount(ResourceType.WOOD));
        fixture.outbound.clear();

        var enemyTrade = fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(5, ResourceType.WOOD, 2, ResourceType.FOOD));

        assertFalse(enemyTrade.result().accepted());
        assertEquals("ACTION_NOT_PERMITTED", fixture.errorCode());
        assertEquals(3, fixture.match.revision());
    }

    @Test
    void requesterCanCancelAPendingOfferOnALaterTurn() {
        Fixture fixture = new Fixture();
        fixture.activate();
        fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(9, ResourceType.WOOD, 3, ResourceType.STONE));
        String offerId = ((ActionResponse) fixture.outbound.get(0).message().payload())
                .result().get("tradeOfferId");
        fixture.outbound.clear();
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        fixture.outbound.clear();
        fixture.send(fixture.guestConnection, MatchActions.END_TURN, Map.of());
        fixture.outbound.clear();
        AuthoritativeMatchState beforeCancel = fixture.match.snapshotCopy().value();
        int availableWood = fixture.treasury(beforeCancel, fixture.host).getAmount(ResourceType.WOOD);
        int reservedWood = fixture.treasury(beforeCancel, fixture.host).getReservedAmount(ResourceType.WOOD);

        var cancelled = fixture.send(fixture.hostConnection, MatchActions.CANCEL_TRADE_OFFER,
                Map.of("tradeOfferId", offerId));

        assertTrue(cancelled.result().accepted());
        AuthoritativeMatchState state = fixture.saved();
        assertEquals(availableWood + reservedWood,
                fixture.treasury(state, fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(0, fixture.treasury(state, fixture.host).getReservedAmount(ResourceType.WOOD));
        assertTrue(state.tradeOffer(TradeOfferId.parse(offerId)).isEmpty());
    }

    @Test
    void concurrentAcceptanceCanSettleTheSameOfferOnlyOnce() throws Exception {
        Fixture fixture = new Fixture();
        fixture.activate();
        fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(10, ResourceType.WOOD, 5, ResourceType.FOOD));
        String offerId = ((ActionResponse) fixture.outbound.get(0).message().payload())
                .result().get("tradeOfferId");
        fixture.outbound.clear();
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        fixture.outbound.clear();
        AuthoritativeMatchState before = fixture.match.snapshotCopy().value();
        int guestWood = fixture.treasury(before, fixture.guest).getAmount(ResourceType.WOOD);
        int guestFood = fixture.treasury(before, fixture.guest).getAmount(ResourceType.FOOD);
        var first = fixture.messages.actionRequest(new ActionRequest(
                MatchActions.ACCEPT_TRADE_OFFER, Map.of("tradeOfferId", offerId)));
        var second = fixture.messages.actionRequest(new ActionRequest(
                MatchActions.ACCEPT_TRADE_OFFER, Map.of("tradeOfferId", offerId)));
        var executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<server.concurrent.CommandExecution<server.action.ActionDecision>>> tasks = List.of(
                    () -> fixture.match.handle(fixture.guestConnection, first),
                    () -> fixture.match.handle(fixture.guestConnection, second));
            var results = executor.invokeAll(tasks).stream().map(future -> {
                try {
                    return future.get();
                } catch (Exception exception) {
                    throw new AssertionError(exception);
                }
            }).toList();

            assertEquals(1, results.stream().filter(result -> result.result().accepted()).count());
            assertEquals(1, results.stream().filter(server.concurrent.CommandExecution::stateChanged).count());
            assertEquals(4, fixture.match.revision());
            AuthoritativeMatchState settled = fixture.saved();
            assertEquals(guestWood + 10,
                    fixture.treasury(settled, fixture.guest).getAmount(ResourceType.WOOD));
            assertEquals(guestFood - 5,
                    fixture.treasury(settled, fixture.guest).getAmount(ResourceType.FOOD));
            assertTrue(settled.tradeOffer(TradeOfferId.parse(offerId)).isEmpty());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void fullRecipientStorageRejectsSettlementWithoutLosingThePendingOffer() {
        Fixture fixture = new Fixture();
        fixture.treasury(fixture.state, fixture.guest).addResource(ResourceType.WOOD, 50);
        fixture.activate();
        fixture.send(fixture.hostConnection, MatchActions.CREATE_TRADE_OFFER,
                fixture.offer(10, ResourceType.WOOD, 5, ResourceType.FOOD));
        String offerId = ((ActionResponse) fixture.outbound.get(0).message().payload())
                .result().get("tradeOfferId");
        fixture.outbound.clear();
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        fixture.outbound.clear();
        AuthoritativeMatchState beforeAccept = fixture.match.snapshotCopy().value();
        int hostAvailableWood = fixture.treasury(beforeAccept, fixture.host).getAmount(ResourceType.WOOD);
        int hostReservedWood = fixture.treasury(beforeAccept, fixture.host)
                .getReservedAmount(ResourceType.WOOD);
        int guestFood = fixture.treasury(beforeAccept, fixture.guest).getAmount(ResourceType.FOOD);
        int guestWood = fixture.treasury(beforeAccept, fixture.guest).getAmount(ResourceType.WOOD);

        var rejected = fixture.send(fixture.guestConnection, MatchActions.ACCEPT_TRADE_OFFER,
                Map.of("tradeOfferId", offerId));

        assertFalse(rejected.result().accepted());
        assertEquals("ACTION_NOT_PERMITTED", fixture.errorCode());
        assertEquals(3, fixture.match.revision());
        AuthoritativeMatchState state = fixture.match.snapshotCopy().value();
        assertEquals(guestFood, fixture.treasury(state, fixture.guest).getAmount(ResourceType.FOOD));
        assertEquals(guestWood, fixture.treasury(state, fixture.guest).getAmount(ResourceType.WOOD));
        assertEquals(hostAvailableWood,
                fixture.treasury(state, fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(hostReservedWood,
                fixture.treasury(state, fixture.host).getReservedAmount(ResourceType.WOOD));
        assertTrue(state.tradeOffer(TradeOfferId.parse(offerId)).isPresent());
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

        private Map<String, String> offer(
                int offeredAmount,
                ResourceType offeredType,
                int requestedAmount,
                ResourceType requestedType
        ) {
            return Map.of(
                    "targetPlayerId", guest.toString(),
                    "offer." + offeredType.name(), String.valueOf(offeredAmount),
                    "request." + requestedType.name(), String.valueOf(requestedAmount));
        }

        private String errorCode() {
            return ((ErrorResponse) outbound.get(0).message().payload()).code();
        }

        private AuthoritativeMatchState saved() {
            return new MatchSaveCodec().decode(saves.load(match.id()).orElseThrow());
        }

        private Treasury treasury(AuthoritativeMatchState matchState, OwnerId playerId) {
            return matchState.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
        }
    }
}

package server.game;

import model.climate.MapPosition;
import model.entity.OwnerId;
import model.units.Unit;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import protocol.message.StateUpdateBroadcast;
import server.action.ActionDecision;
import server.concurrent.CommandExecution;
import server.concurrent.DispatchReport;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnlineMatchActionTest {
    @Test
    void inactivePlayerIsRejectedWithoutChangingRevisionOrTurn() {
        Fixture fixture = new Fixture();
        fixture.activate();

        CommandExecution<ActionDecision> execution = fixture.match.handle(fixture.guestConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of())));

        assertFalse(execution.stateChanged());
        assertFalse(execution.result().accepted());
        assertEquals(1, execution.revision());
        assertEquals(1, fixture.match.revision());
        ErrorResponse error = (ErrorResponse) fixture.outbound.get(0).message().payload();
        assertEquals("NOT_ACTIVE_PLAYER", error.code());
    }

    @Test
    void activeEndTurnAdvancesOncePersistsAndBroadcastsFilteredStateToEveryPlayer() {
        Fixture fixture = new Fixture();
        fixture.activate();

        CommandExecution<ActionDecision> execution = fixture.match.handle(fixture.hostConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of())));

        assertTrue(execution.result().accepted());
        assertTrue(execution.stateChanged());
        assertEquals(2, execution.revision());
        assertEquals(3, fixture.outbound.size());
        assertEquals(2, fixture.outbound.stream()
                .filter(message -> message.message().payload() instanceof StateUpdateBroadcast).count());
        assertEquals(2, fixture.saves.load(fixture.match.id()).orElseThrow().revision());
        AuthoritativeMatchState state = fixture.match.snapshotCopy().value();
        assertEquals(fixture.guest, state.activePlayerId());
        assertEquals(2, state.requirePlayer(fixture.host).gameState().getCurrentTurn());
    }

    @Test
    void twoConcurrentEndTurnRequestsCanCommitOnlyOnce() throws Exception {
        Fixture fixture = new Fixture();
        fixture.activate();
        var first = fixture.messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of()));
        var second = fixture.messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of()));
        var executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<CommandExecution<ActionDecision>>> calls = List.of(
                    () -> fixture.match.handle(fixture.hostConnection, first),
                    () -> fixture.match.handle(fixture.hostConnection, second)
            );
            var results = executor.invokeAll(calls).stream().map(future -> {
                try {
                    return future.get();
                } catch (Exception exception) {
                    throw new AssertionError(exception);
                }
            }).toList();

            assertEquals(1, results.stream().filter(result -> result.result().accepted()).count());
            assertEquals(1, results.stream().filter(CommandExecution::stateChanged).count());
            assertEquals(2, fixture.match.revision());
            assertEquals(fixture.guest, fixture.match.snapshotCopy().value().activePlayerId());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void validMoveConsumesServerCalculatedApAndPublishesTheCommittedPosition() {
        Fixture fixture = new Fixture();
        fixture.activate();
        AuthoritativeMatchState copy = fixture.match.snapshotCopy().value();
        MatchPlayer active = copy.requirePlayer(fixture.host);
        MoveTarget target = findValidMove(copy, active);

        CommandExecution<ActionDecision> execution = fixture.match.handle(fixture.hostConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.MOVE_UNIT, Map.of(
                        "unitId", target.unit().getId().toString(),
                        "row", String.valueOf(target.position().row()),
                        "column", String.valueOf(target.position().column())
                ))));

        assertTrue(execution.result().accepted());
        assertTrue(execution.stateChanged());
        Unit moved = fixture.match.snapshotCopy().value()
                .findUnit(target.unit().getId().toString()).orElseThrow();
        assertEquals(target.position().row(), moved.getCurrentHex().getRow());
        assertEquals(target.position().column(), moved.getCurrentHex().getCol());
        assertTrue(moved.getActionPoints() < target.unit().getActionPoints());
    }

    @Test
    void playerCannotMoveAnotherPlayersUnitOrForgeOwnership() {
        Fixture fixture = new Fixture();
        fixture.activate();
        Unit guestUnit = fixture.match.snapshotCopy().value().requirePlayer(fixture.guest)
                .gameState().getPlayerUnits().get(0);

        var notOwner = fixture.match.handle(fixture.hostConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.MOVE_UNIT, Map.of(
                        "unitId", guestUnit.getId().toString(), "row", "0", "column", "0"))));
        var forged = fixture.match.handle(fixture.hostConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of(
                        "playerId", fixture.guest.toString()))));

        assertFalse(notOwner.result().accepted());
        assertFalse(forged.result().accepted());
        List<String> codes = fixture.outbound.stream().map(OutboundMessage::message)
                .map(message -> message.payload())
                .filter(ErrorResponse.class::isInstance).map(ErrorResponse.class::cast)
                .map(ErrorResponse::code).toList();
        assertTrue(codes.contains("NOT_OWNER"));
        assertTrue(codes.contains("FORGED_IDENTITY"));
        assertEquals(1, fixture.match.revision());
    }

    @Test
    void anyMatchMemberCanRequestAReadOnlyRefreshOutsideTheirTurn() {
        Fixture fixture = new Fixture();
        fixture.activate();

        CommandExecution<ActionDecision> execution = fixture.match.handle(fixture.guestConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.REQUEST_STATE, Map.of())));

        assertTrue(execution.result().accepted());
        assertFalse(execution.stateChanged());
        assertEquals(1, execution.revision());
        assertEquals(2, fixture.outbound.size());
        assertTrue(fixture.outbound.stream().anyMatch(message ->
                message.message().payload() instanceof StateUpdateBroadcast));
    }

    @Test
    void disconnectedActivePlayerKeepsTurnUntilGraceDeadlineThenServerSkipsExactlyOnce() {
        AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        OwnerId host = state.players().get(0).playerId();
        OwnerId guest = state.players().get(1).playerId();
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        ConnectionId hostConnection = ConnectionId.create();
        ConnectionId guestConnection = ConnectionId.create();
        identities.authenticate(hostConnection, host);
        identities.authenticate(guestConnection, guest);
        Instant now = Instant.parse("2026-09-06T15:00:00Z");
        OnlineMatch match = new OnlineMatch(state, identities,
                sent -> DispatchReport.complete(sent.size()), new InMemoryMatchSaveStore(),
                Clock.fixed(now, ZoneOffset.UTC));

        assertTrue(match.disconnect(host, Duration.ofSeconds(90)).stateChanged());
        assertFalse(match.expireDisconnectedTurn(host, now.plusSeconds(89)).stateChanged());
        assertEquals(host, match.snapshotCopy().value().activePlayerId());
        assertTrue(match.expireDisconnectedTurn(host, now.plusSeconds(90)).stateChanged());
        assertEquals(guest, match.snapshotCopy().value().activePlayerId());
        assertFalse(match.expireDisconnectedTurn(host, now.plusSeconds(180)).stateChanged());
        assertEquals(3, match.revision());
    }

    @Test
    void eliminatedPlayerCanRefreshStateButCannotPerformGameActions() {
        AuthoritativeMatchState state = MatchTestFactory.create(3).state();
        OwnerId eliminated = state.players().get(0).playerId();
        state.requirePlayer(eliminated).gameState().getPlayerTownHall().destroy();
        state.resolveDefeatedPlayers();
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        ConnectionId connection = ConnectionId.create();
        identities.authenticate(connection, eliminated);
        CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        OnlineMatch match = new OnlineMatch(state, identities, sent -> {
            outbound.addAll(sent);
            return DispatchReport.complete(sent.size());
        }, new InMemoryMatchSaveStore());
        MessageFactory messages = new MessageFactory();

        var rejected = match.handle(connection,
                messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of())));
        var refreshed = match.handle(connection,
                messages.actionRequest(new ActionRequest(MatchActions.REQUEST_STATE, Map.of())));

        assertFalse(rejected.result().accepted());
        assertEquals("ACTION_NOT_PERMITTED",
                ((ErrorResponse) outbound.get(0).message().payload()).code());
        assertTrue(refreshed.result().accepted());
        assertFalse(refreshed.stateChanged());
    }

    private static MoveTarget findValidMove(AuthoritativeMatchState state, MatchPlayer player) {
        ServerMovementService movement = new ServerMovementService();
        for (Unit unit : player.gameState().getPlayerUnits()) {
            for (var hex : state.gameMap().getAllHexes()) {
                MoveEvaluation result = movement.evaluate(state, player.playerId(), unit,
                        hex.getRow(), hex.getCol());
                if (result.allowed()) return new MoveTarget(unit, new MapPosition(hex.getRow(), hex.getCol()));
            }
        }
        throw new AssertionError("balanced starting position contains no valid move");
    }

    private record MoveTarget(Unit unit, MapPosition position) {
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
            assertEquals(2, outbound.size());
            assertNotNull(saves.load(match.id()).orElseThrow());
            outbound.clear();
        }
    }
}

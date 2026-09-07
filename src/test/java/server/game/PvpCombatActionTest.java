package server.game;

import model.buildings.Farm;
import model.combat.CombatSide;
import model.combat.damage.MilitaryDamageChain;
import model.entity.OwnerId;
import model.map.Hex;
import model.map.HexUtils;
import model.units.Archer;
import model.units.Catapult;
import model.units.Cavalry;
import model.units.MilitaryUnit;
import model.units.Swordsman;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.BattleReportBroadcast;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import server.combat.PvpCombatEvaluation;
import server.combat.ServerPvpCombatService;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;
import server.concurrent.DispatchReport;
import server.identity.ConnectionIdentity;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;
import server.persistence.MatchSaveCodec;
import server.validation.ActionValidationCode;
import server.validation.AuthenticatedAction;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PvpCombatActionTest {
    @Test
    void warDeclarationIsTurnBoundSymmetricBroadcastAndPersistent() {
        CombatFixture fixture = new CombatFixture();
        ConnectionId hostConnection = ConnectionId.create();
        ConnectionId guestConnection = ConnectionId.create();
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        identities.authenticate(hostConnection, fixture.host);
        identities.authenticate(guestConnection, fixture.guest);
        CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        InMemoryMatchSaveStore saves = new InMemoryMatchSaveStore();
        OnlineMatch match = new OnlineMatch(fixture.state, identities, sent -> {
            outbound.addAll(sent);
            return DispatchReport.complete(sent.size());
        }, saves);
        MessageFactory messages = new MessageFactory();

        var rejected = match.handle(guestConnection, messages.actionRequest(new ActionRequest(
                MatchActions.DECLARE_WAR, Map.of("targetPlayerId", fixture.host.toString()))));

        assertFalse(rejected.result().accepted());
        assertEquals("NOT_ACTIVE_PLAYER", ((ErrorResponse) outbound.get(0).message().payload()).code());
        assertEquals(1, match.revision());
        outbound.clear();

        var accepted = match.handle(hostConnection, messages.actionRequest(new ActionRequest(
                MatchActions.DECLARE_WAR, Map.of("targetPlayerId", fixture.guest.toString()))));

        assertTrue(accepted.result().accepted());
        assertEquals(2, match.revision());
        assertEquals(3, outbound.size());
        AuthoritativeMatchState saved = new MatchSaveCodec().decode(
                saves.load(match.id()).orElseThrow());
        assertTrue(saved.areEnemies(fixture.host, fixture.guest));
        assertTrue(saved.areEnemies(fixture.guest, fixture.host));
    }

    @Test
    void exhaustedAttackerIsRejectedBeforeAnyCombatMutation() {
        CombatFixture fixture = new CombatFixture();
        Swordsman attacker = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        Swordsman defender = fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        fixture.state.declareWar(fixture.host, fixture.guest);
        attacker.decreaseActionPoints(attacker.getActionPoints());
        ConnectionId hostConnection = ConnectionId.create();
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        identities.authenticate(hostConnection, fixture.host);
        CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        OnlineMatch match = new OnlineMatch(fixture.state, identities, sent -> {
            outbound.addAll(sent);
            return DispatchReport.complete(sent.size());
        }, new InMemoryMatchSaveStore());

        var execution = match.handle(hostConnection, new MessageFactory().actionRequest(
                new ActionRequest(MatchActions.ATTACK_HEX, Map.of(
                        "attackerUnitId", attacker.getId().toString(),
                        "targetRow", String.valueOf(fixture.defenderHex.getRow()),
                        "targetColumn", String.valueOf(fixture.defenderHex.getCol())))));

        assertFalse(execution.result().accepted());
        assertEquals("INSUFFICIENT_ACTION_POINTS",
                ((ErrorResponse) outbound.get(0).message().payload()).code());
        assertEquals(defender.getMaxHitPoints(), defender.getHitPoints());
        assertEquals(1, match.revision());
    }

    @Test
    void archerCanResolveAUnitBattleFromTwoHexesAway() {
        CombatFixture fixture = new CombatFixture(2);
        Archer attacker = fixture.addHost(new Archer(fixture.host, fixture.attackerHex));
        Swordsman defender = fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        fixture.state.declareWar(fixture.host, fixture.guest);
        ServerPvpCombatService combat = fixture.service(new ArrayDeque<>(List.of(6, 1))::removeFirst);

        PvpCombatEvaluation evaluation = combat.evaluate(fixture.state, fixture.action(attacker));
        var result = combat.execute(fixture.state, fixture.host, evaluation).result();

        assertTrue(evaluation.allowed());
        assertEquals(2, result.distance());
        assertFalse(defender.isAlive());
        assertEquals(attacker.getMaxActionPoints() - 1, attacker.getActionPoints());
    }

    @Test
    void swordsmanCannotAttackFromTwoHexesAway() {
        CombatFixture fixture = new CombatFixture(2);
        Swordsman attacker = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        fixture.state.declareWar(fixture.host, fixture.guest);

        PvpCombatEvaluation evaluation = fixture.service(() -> 6)
                .evaluate(fixture.state, fixture.action(attacker));

        assertFalse(evaluation.allowed());
        assertEquals(ActionValidationCode.ACTION_NOT_PERMITTED,
                evaluation.rejection().orElseThrow().code());
        assertEquals(attacker.getMaxActionPoints(), attacker.getActionPoints());
    }

    @Test
    void neutralPlayerCannotBeAttackedAndRejectedCombatConsumesNoActionPoints() {
        CombatFixture fixture = new CombatFixture();
        Swordsman attacker = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        int before = attacker.getActionPoints();

        PvpCombatEvaluation evaluation = fixture.service(() -> 6).evaluate(
                fixture.state, fixture.action(attacker));

        assertFalse(evaluation.allowed());
        assertEquals(ActionValidationCode.ACTION_NOT_PERMITTED,
                evaluation.rejection().orElseThrow().code());
        assertEquals(before, attacker.getActionPoints());
    }

    @Test
    void alliedPlayerCannotBeAttackedAndRejectedCombatConsumesNoActionPoints() {
        CombatFixture fixture = new CombatFixture();
        Swordsman attacker = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes("allied-combat".getBytes())),
                MatchTestFactory.NOW, fixture.host, fixture.guest);
        fixture.state.requestAlliance(request);
        fixture.state.acceptAlliance(request.id(), fixture.guest);
        int before = attacker.getActionPoints();

        PvpCombatEvaluation evaluation = fixture.service(() -> 6).evaluate(
                fixture.state, fixture.action(attacker));

        assertFalse(evaluation.allowed());
        assertEquals(ActionValidationCode.ACTION_NOT_PERMITTED,
                evaluation.rejection().orElseThrow().code());
        assertEquals(before, attacker.getActionPoints());
    }

    @Test
    void tieFavorsDefenderAndOnlyAttackingUnitsSpendOneActionPoint() {
        CombatFixture fixture = new CombatFixture();
        Swordsman attacker = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        Swordsman defender = fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        int defenderActionPoints = defender.getActionPoints();
        fixture.state.declareWar(fixture.host, fixture.guest);
        ServerPvpCombatService combat = fixture.service(() -> 4);
        PvpCombatEvaluation evaluation = combat.evaluate(fixture.state, fixture.action(attacker));

        var result = combat.execute(fixture.state, fixture.host, evaluation).result();

        assertTrue(evaluation.allowed());
        assertEquals(CombatSide.DEFENDER, result.comparisons().get(0).winner());
        assertFalse(attacker.isAlive());
        assertTrue(defender.isAlive());
        assertEquals(defenderActionPoints, defender.getActionPoints());
        assertEquals(1, result.attackerHitsTaken());
        assertEquals(0, result.defenderHitsTaken());
    }

    @Test
    void everyParticipatingUnitRollsAndDamageUsesSwordArcherCavalryPriority() {
        CombatFixture fixture = new CombatFixture();
        Swordsman attackerSword = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        Archer attackerArcher = fixture.addHost(new Archer(fixture.host, fixture.attackerHex));
        Cavalry attackerCavalry = fixture.addHost(new Cavalry(fixture.host, fixture.attackerHex));
        Swordsman defenderSword = fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        Archer defenderArcher = fixture.addGuest(new Archer(fixture.guest, fixture.defenderHex));
        Cavalry defenderCavalry = fixture.addGuest(new Cavalry(fixture.guest, fixture.defenderHex));
        fixture.state.declareWar(fixture.host, fixture.guest);
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 6, 6, 1, 1, 1));
        ServerPvpCombatService combat = fixture.service(dice::removeFirst);

        var result = combat.execute(fixture.state, fixture.host,
                combat.evaluate(fixture.state, fixture.action(attackerSword))).result();

        assertEquals(3, result.attackerRolls().size());
        assertEquals(3, result.defenderRolls().size());
        assertEquals(3, result.defenderHitsTaken());
        assertFalse(defenderSword.isAlive());
        assertFalse(defenderArcher.isAlive());
        assertTrue(defenderCavalry.isAlive());
        assertEquals(1, defenderCavalry.getRemainingCombatHits());
        assertEquals(attackerSword.getMaxActionPoints() - 1, attackerSword.getActionPoints());
        assertEquals(attackerArcher.getMaxActionPoints() - 1, attackerArcher.getActionPoints());
        assertEquals(attackerCavalry.getMaxActionPoints() - 1, attackerCavalry.getActionPoints());
    }

    @Test
    void structuresReceiveExactFixedDamageFromEveryEligibleUnitWithoutDice() {
        CombatFixture fixture = new CombatFixture();
        Swordsman sword = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        Cavalry cavalry = fixture.addHost(new Cavalry(fixture.host, fixture.attackerHex));
        Catapult catapult = fixture.addHost(new Catapult(fixture.host, fixture.attackerHex));
        Farm farm = new Farm(fixture.guest);
        assertTrue(farm.placeOn(fixture.defenderHex));
        fixture.state.declareWar(fixture.host, fixture.guest);
        ServerPvpCombatService combat = fixture.service(() -> 6);

        var result = combat.execute(fixture.state, fixture.host,
                combat.evaluate(fixture.state, fixture.action(sword))).result();

        assertEquals(39, result.structureDamage());
        assertTrue(result.attackerRolls().isEmpty());
        assertEquals(sword.getMaxActionPoints() - 1, sword.getActionPoints());
        assertEquals(cavalry.getMaxActionPoints() - 1, cavalry.getActionPoints());
        assertEquals(catapult.getMaxActionPoints() - 1, catapult.getActionPoints());
    }

    @Test
    void authoritativeActionPersistsCombatAndSendsPrivateDefenderReport() {
        CombatFixture fixture = new CombatFixture();
        Swordsman attacker = fixture.addHost(new Swordsman(fixture.host, fixture.attackerHex));
        fixture.addGuest(new Swordsman(fixture.guest, fixture.defenderHex));
        fixture.state.declareWar(fixture.host, fixture.guest);
        ConnectionId hostConnection = ConnectionId.create();
        ConnectionId guestConnection = ConnectionId.create();
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        identities.authenticate(hostConnection, fixture.host);
        identities.authenticate(guestConnection, fixture.guest);
        CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        InMemoryMatchSaveStore saves = new InMemoryMatchSaveStore();
        OnlineMatch match = new OnlineMatch(fixture.state, identities, sent -> {
            outbound.addAll(sent);
            return DispatchReport.complete(sent.size());
        }, saves);

        var execution = match.handle(hostConnection, new MessageFactory().actionRequest(
                new ActionRequest(MatchActions.ATTACK_HEX, Map.of(
                        "attackerUnitId", attacker.getId().toString(),
                        "targetRow", String.valueOf(fixture.defenderHex.getRow()),
                        "targetColumn", String.valueOf(fixture.defenderHex.getCol())))));

        assertTrue(execution.result().accepted());
        assertEquals(2, execution.revision());
        assertEquals(4, outbound.size());
        ActionResponse response = (ActionResponse) outbound.get(0).message().payload();
        assertEquals("PVP_COMBAT_RESOLVED", response.resultCode());
        List<OutboundMessage> reports = outbound.stream().filter(message ->
                message.message().payload() instanceof BattleReportBroadcast).toList();
        assertEquals(1, reports.size());
        assertEquals(guestConnection, reports.get(0).recipient());
        assertEquals(2, saves.load(match.id()).orElseThrow().revision());
        AuthoritativeMatchState persisted = new MatchSaveCodec().decode(
                saves.load(match.id()).orElseThrow());
        assertTrue(persisted.areEnemies(fixture.host, fixture.guest));
    }

    private static final class CombatFixture {
        private final AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        private final OwnerId host = state.players().get(0).playerId();
        private final OwnerId guest = state.players().get(1).playerId();
        private final Hex attackerHex;
        private final Hex defenderHex;

        private CombatFixture() {
            this(1);
        }

        private CombatFixture(int distance) {
            List<Hex> pair = emptyVisiblePair(state, host, distance);
            attackerHex = pair.get(0);
            defenderHex = pair.get(1);
        }

        private <T extends MilitaryUnit> T addHost(T unit) {
            assertTrue(state.requirePlayer(host).gameState().addUnit(unit));
            state.refreshExploration();
            return unit;
        }

        private <T extends MilitaryUnit> T addGuest(T unit) {
            assertTrue(state.requirePlayer(guest).gameState().addUnit(unit));
            return unit;
        }

        private ServerPvpCombatService service(model.combat.CombatDiceRoller dice) {
            return new ServerPvpCombatService(ignored -> dice, new MilitaryDamageChain());
        }

        private AuthenticatedAction action(MilitaryUnit attacker) {
            ConnectionId connectionId = ConnectionId.create();
            return new AuthenticatedAction(new ConnectionIdentity(connectionId, host, MatchTestFactory.NOW),
                    new MessageFactory().actionRequest(new ActionRequest(MatchActions.ATTACK_HEX, Map.of(
                            "attackerUnitId", attacker.getId().toString(),
                            "targetRow", String.valueOf(defenderHex.getRow()),
                            "targetColumn", String.valueOf(defenderHex.getCol())))));
        }

        private static List<Hex> emptyVisiblePair(
                AuthoritativeMatchState state,
                OwnerId viewer,
                int distance
        ) {
            var visible = state.visibleHexes(viewer);
            for (Hex first : state.gameMap().getAllHexes()) {
                if (first == null || first.hasUnits() || first.getBuilding() != null) continue;
                for (Hex second : state.gameMap().getAllHexes()) {
                    if (!second.hasUnits() && second.getBuilding() == null
                            && HexUtils.distance(state.gameMap(), first, second) == distance
                            && visible.contains(new model.climate.MapPosition(second.getRow(), second.getCol()))) {
                        return List.of(first, second);
                    }
                }
            }
            throw new AssertionError("test map contains no empty visible adjacent pair");
        }
    }
}

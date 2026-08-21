package controller;

import controller.combat.CombatController;
import controller.scenario.EvaluationScenarioFactory;
import controller.trade.TradeController;
import controller.tribe.TribeController;
import model.buildings.Bazaar;
import model.buildings.TradingPost;
import model.climate.DisasterType;
import model.climate.Season;
import model.game.GameState;
import model.happiness.HappinessStatus;
import model.map.Hex;
import model.notification.NotificationType;
import model.scenario.EvaluationScenario;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.mission.MissionStatus;
import model.tribe.relation.TribeRelationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvaluationScenarioRegressionTest {
    private final EvaluationScenarioFactory factory = new EvaluationScenarioFactory();

    @Test
    void everyEvaluationScenarioIsSmallRepeatableAndSerializable(@TempDir Path temporaryDirectory) {
        for (EvaluationScenario scenario : EvaluationScenario.values()) {
            GameState first = factory.create(scenario);
            GameState second = factory.create(scenario);

            assertEquals(9, first.getGameMap().getHeight());
            assertEquals(12, first.getGameMap().getWidth());
            assertEquals(mapSignature(first), mapSignature(second));
            assertEquals(unitSignature(first), unitSignature(second));
            assertEquals(tribeSignature(first), tribeSignature(second));
            assertEquals(first.getCurrentTurn(), second.getCurrentTurn());
            assertEquals(first.getClimateState().getSeason(), second.getClimateState().getSeason());
            assertTrue(first.getNotificationCenter().getNotifications().stream()
                    .anyMatch(notification -> notification.type() == NotificationType.EVALUATION_SCENARIO));

            GameSaveManager saveManager = new GameSaveManager(
                    temporaryDirectory.resolve(scenario.name().toLowerCase() + ".dat"));
            assertTrue(saveManager.save(first));
            GameState loaded = saveManager.load().orElseThrow();
            assertEquals(mapSignature(first), mapSignature(loaded));
            assertEquals(unitSignature(first), unitSignature(loaded));
            assertEquals(tribeSignature(first), tribeSignature(loaded));
        }
    }

    @Test
    void combatScenarioStartsWithAPlayableProtectedFrontline() {
        GameState state = factory.create(EvaluationScenario.COMBAT_COMMAND);
        Hex attacker = state.getGameMap().getHex(4, 5);
        Hex defender = state.getGameMap().getHex(4, 6);

        assertEquals(3, state.getPlayerMilitaryUnits().size());
        assertEquals(2, defender.getUnitCount());
        assertTrue(state.getGameMap().getEdge(attacker, defender).orElseThrow().getWall().isPresent());
        assertEquals(TribeRelationStatus.ENEMY, state.getKnownTribes().get(0).getRelationStatus());
        assertTrue(new CombatController(state).attackUnits(attacker, defender).successful());
    }

    @Test
    void diplomacyScenarioDemonstratesEveryRelationAndActionPrerequisite() {
        GameState state = factory.create(EvaluationScenario.DIPLOMATIC_CROSSROADS);
        TribeController tribeController = new TribeController(state);
        Tribe farmer = tribe(state, TribeType.FARMER);
        Tribe trader = tribe(state, TribeType.TRADER);
        Tribe warrior = tribe(state, TribeType.WARRIOR);

        assertEquals(List.of(TribeRelationStatus.values()), state.getKnownTribes().stream()
                .map(Tribe::getRelationStatus)
                .distinct()
                .sorted(java.util.Comparator.comparingInt(Enum::ordinal))
                .toList());
        assertEquals(MissionStatus.AVAILABLE, farmer.getMission().orElseThrow().getStatus());
        assertTrue(tribeController.getMissionAcceptAvailability(farmer.getId()).available());
        assertTrue(new TradeController(state).getTribeAvailability(farmer.getId()).available());
        assertTrue(new TradeController(state).getTribeAvailability(trader.getId()).available());
        assertFalse(new TradeController(state).getTribeAvailability(warrior.getId()).available());
        assertTrue(state.getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding).anyMatch(Bazaar.class::isInstance));
        assertTrue(state.getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding).anyMatch(TradingPost.class::isInstance));
    }

    @Test
    void missionAvailabilityExplainsMissingResourcesWithoutMutatingProgress() {
        GameState state = factory.create(EvaluationScenario.DIPLOMATIC_CROSSROADS);
        Tribe farmer = tribe(state, TribeType.FARMER);
        TribeController controller = new TribeController(state);
        assertTrue(controller.acceptMission(farmer.getId()).successful());
        int wood = state.getPlayerTownHall().getTreasury().getAmount(model.resources.ResourceType.WOOD);
        int stone = state.getPlayerTownHall().getTreasury().getAmount(model.resources.ResourceType.STONE);
        assertTrue(state.getPlayerTownHall().getTreasury().consumeResource(model.resources.ResourceType.WOOD, wood));
        assertTrue(state.getPlayerTownHall().getTreasury().consumeResource(model.resources.ResourceType.STONE, stone));

        var unavailable = controller.getMissionObjectiveAvailability(farmer.getId());

        assertFalse(unavailable.available());
        assertTrue(unavailable.message().contains("20 Wood"));
        assertEquals(MissionStatus.ACTIVE, farmer.getMission().orElseThrow().getStatus());

        state.getPlayerTownHall().getTreasury().addResource(model.resources.ResourceType.WOOD, 20);
        state.getPlayerTownHall().getTreasury().addResource(model.resources.ResourceType.STONE, 10);

        assertTrue(controller.getMissionObjectiveAvailability(farmer.getId()).available());
    }

    @Test
    void resilienceScenarioExposesClimateInfrastructureAndGoldenAge() {
        GameState state = factory.create(EvaluationScenario.RESILIENT_EMPIRE);

        assertEquals(11, state.getCurrentTurn());
        assertEquals(Season.SUMMER, state.getClimateState().getSeason());
        assertEquals(HappinessStatus.GOLDEN_AGE, state.getHappiness().getStatus());
        assertEquals(DisasterType.FLOOD,
                state.getClimateState().getLatestDisaster().orElseThrow().type());
        assertEquals(3, state.getGameMap().getAllHexes().stream().filter(Hex::hasRoad).count());
        assertEquals(1, state.getGameMap().getEdges().stream()
                .filter(edge -> edge.getWall().isPresent()).count());
        assertEquals(4, state.getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(building -> building != null && !building.equals(state.getPlayerTownHall()))
                .count());
    }

    private Tribe tribe(GameState state, TribeType type) {
        return state.getKnownTribes().stream()
                .filter(tribe -> tribe.getType() == type)
                .findFirst()
                .orElseThrow();
    }

    private List<String> mapSignature(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .map(hex -> hex.getRow() + ":" + hex.getCol()
                        + ":" + hex.getTerrainType()
                        + ":" + hex.getResourceType()
                        + ":" + hex.isDiscovered()
                        + ":" + hex.isInsideBorder()
                        + ":" + (hex.getBuilding() == null ? "-" : hex.getBuilding().getClass().getSimpleName())
                        + ":" + hex.hasRoad())
                .toList();
    }

    private List<String> unitSignature(GameState state) {
        return state.getActiveUnits().stream()
                .map(unit -> unit.getClass().getSimpleName()
                        + ":" + state.isPlayerOwned(unit)
                        + ":" + unit.getCurrentHex().getRow()
                        + ":" + unit.getCurrentHex().getCol())
                .sorted()
                .toList();
    }

    private List<String> tribeSignature(GameState state) {
        return state.getTribes().stream()
                .map(tribe -> tribe.getType()
                        + ":" + tribe.getRelationStatus()
                        + ":" + tribe.getRelationScore()
                        + ":" + tribe.getCampHex().getRow()
                        + ":" + tribe.getCampHex().getCol()
                        + ":" + tribe.getMission().map(mission -> mission.getStatus().name()).orElse("-"))
                .sorted()
                .collect(Collectors.toList());
    }
}

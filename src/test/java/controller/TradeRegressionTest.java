package controller;

import controller.trade.TradeController;
import model.buildings.Bazaar;
import model.buildings.BuildingType;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.buildings.TradingPost;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyManager;
import model.trade.BazaarTradeTier;
import model.trade.TradeOffer;
import model.tribe.Tribe;
import model.tribe.TribeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeRegressionTest {
    @Test
    void bazaarUsesFixedTiersFlooredRatesAndPerTargetTurnLimit() {
        TradeFixture fixture = fixture(TribeType.FARMER);
        fixture.treasury().addResource(ResourceType.WOOD, 100);
        TradeController controller = new TradeController(fixture.state());

        assertFalse(controller.previewBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_TWO,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 99)).successful());
        var completed = controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10));

        assertTrue(completed.successful());
        assertEquals(5, completed.quote().receivedAmount());
        assertEquals(90, fixture.treasury().getAmount(ResourceType.WOOD));
        assertEquals(5, fixture.treasury().getAmount(ResourceType.FOOD));
        assertFalse(controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.STONE, 10)).successful());
        fixture.state().advanceTurn();
        assertTrue(controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.STONE, 10)).successful());
    }

    @Test
    void failedTradeIsAtomicAndDoesNotConsumeTheTurnLimit() {
        TradeFixture fixture = fixture(TribeType.FARMER);
        fixture.tradingPost().getCurrentHex().setInsideBorder(true);
        fixture.treasury().addResource(ResourceType.WOOD, 20);
        fixture.treasury().addResource(ResourceType.FOOD,
                fixture.treasury().getInventory(ResourceType.FOOD).getMaxCapacity());
        TradeController controller = new TradeController(fixture.state());

        assertFalse(controller.tradeAtTradingPost(fixture.tradingPost().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 20)).successful());
        assertEquals(20, fixture.treasury().getAmount(ResourceType.WOOD));
        assertTrue(controller.getTradingPostAvailability(fixture.tradingPost().getId()).available());
    }

    @Test
    void tradingPostRequiresTerritoryAndHasAnIndependentTurnLimit() {
        TradeFixture fixture = fixture(TribeType.FARMER);
        fixture.treasury().addResource(ResourceType.WOOD, 40);
        TradeController controller = new TradeController(fixture.state());

        assertFalse(controller.getTradingPostAvailability(fixture.tradingPost().getId()).available());
        fixture.tradingPost().getCurrentHex().setInsideBorder(true);
        assertTrue(controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10)).successful());
        assertTrue(controller.tradeAtTradingPost(fixture.tradingPost().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.STONE, 10)).successful());
    }

    @Test
    void tribeRulesEnforceRelationshipTypeAndRequestedResource() {
        TradeFixture farmer = fixture(TribeType.FARMER);
        farmer.treasury().addResource(ResourceType.WOOD, 20);
        TradeController farmerController = new TradeController(farmer.state());

        assertFalse(farmerController.getTribeAvailability(farmer.tribe().getId()).available());
        farmer.tribe().changeRelation(20);
        assertFalse(farmerController.previewTribe(farmer.tribe().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.STONE, 20)).successful());
        assertTrue(farmerController.tradeWithTribe(farmer.tribe().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 20)).successful());

        TradeFixture warrior = fixture(TribeType.WARRIOR);
        warrior.tribe().changeRelation(70);
        assertFalse(new TradeController(warrior.state()).getTribeAvailability(warrior.tribe().getId()).available());
    }

    @Test
    void missionAndAlliedTraderBonusesComposeAndRemainCapped() {
        OwnerId playerId = OwnerId.create();
        Hex[] row = row(14);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 1_000, 10);
        assertTrue(townHall.placeOn(row[0]));
        Tribe farmer = new Tribe("Farmer", TribeType.FARMER, row[10]);
        Tribe trader = new Tribe("Trader", TribeType.TRADER, row[13]);
        farmer.discover();
        trader.discover();
        farmer.changeRelation(20);
        farmer.addTradeRateBonusPercent(10);
        trader.changeRelation(70);
        assertTrue(trader.formAlliance());
        GameState state = new GameState(map, playerId, new DeterministicRandom(61L), townHall,
                List.of(), List.of(farmer, trader));
        townHall.getTreasury().addResource(ResourceType.WOOD, 20);

        var completed = new TradeController(state).tradeWithTribe(farmer.getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 20));

        assertTrue(completed.successful());
        assertEquals(75, completed.quote().baseRatePercent());
        assertEquals(95, completed.quote().effectiveRatePercent());
        assertEquals(19, completed.quote().receivedAmount());
    }

    @Test
    void savePreservesLedgerAndMapObjectIdentity(@TempDir Path tempDirectory) {
        TradeFixture fixture = fixture(TribeType.TRADER);
        fixture.treasury().addResource(ResourceType.WOOD, 20);
        assertTrue(new TradeController(fixture.state()).tradeAtBazaar(fixture.bazaar().getId(),
                BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10)).successful());
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("trade.dat"));

        assertTrue(saveManager.save(fixture.state()));
        GameState loaded = saveManager.load().orElseThrow();
        Bazaar loadedBazaar = assertInstanceOf(Bazaar.class,
                loaded.findBuilding(fixture.bazaar().getId()).orElseThrow());

        assertSame(loadedBazaar, loadedBazaar.getCurrentHex().getBuilding());
        assertFalse(new TradeController(loaded).getBazaarAvailability(loadedBazaar.getId()).available());
    }

    @Test
    void newGamePlacementIsDeterministicAndBazaarRequiresSettlement() {
        GameState first = new GameInitializer().setupNewGame(6_006L);
        GameState second = new GameInitializer().setupNewGame(6_006L);
        List<String> firstPosts = tradingPostPositions(first);
        List<String> secondPosts = tradingPostPositions(second);

        assertTrue(firstPosts.size() >= 2);
        assertEquals(firstPosts, secondPosts);
        Hex target = new Hex(0, 0, 500, TerrainType.PLAINS, null);
        TechnologyManager technologies = new TechnologyManager();
        assertFalse(BuildingType.BAZAAR.canBuildOn(target, technologies, TownHallLevel.BASE_CAMP));
        assertTrue(BuildingType.BAZAAR.canBuildOn(target, technologies, TownHallLevel.SETTLEMENT));

        TownHall townHall = new TownHall(OwnerId.create(), 100, 10);
        assertTrue(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        assertTrue(townHall.upgradeTo(TownHallLevel.CAPITAL));
        assertEquals(500, townHall.getTreasury().getInventory(ResourceType.WOOD).getMaxCapacity());
    }

    private static TradeFixture fixture(TribeType type) {
        OwnerId playerId = OwnerId.create();
        Hex[] row = row(10);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 1_000, 10);
        assertTrue(townHall.placeOn(row[0]));
        Bazaar bazaar = new Bazaar(playerId);
        assertTrue(bazaar.placeOn(row[1]));
        TradingPost tradingPost = new TradingPost(OwnerId.create());
        assertTrue(tradingPost.placeOn(row[2]));
        Tribe tribe = new Tribe(type.getDisplayName(), type, row[9]);
        tribe.discover();
        GameState state = new GameState(map, playerId, new DeterministicRandom(60L), townHall,
                List.of(), List.of(tribe));
        return new TradeFixture(state, townHall.getTreasury(), bazaar, tradingPost, tribe);
    }

    private static Hex[] row(int width) {
        Hex[] row = new Hex[width];
        for (int index = 0; index < width; index++) {
            row[index] = new Hex(0, index, 500, TerrainType.PLAINS, null);
        }
        return row;
    }

    private static List<String> tradingPostPositions(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getBuilding() instanceof TradingPost)
                .map(hex -> hex.getRow() + ":" + hex.getCol())
                .toList();
    }

    private record TradeFixture(GameState state, Treasury treasury, Bazaar bazaar,
                                TradingPost tradingPost, Tribe tribe) {
    }
}

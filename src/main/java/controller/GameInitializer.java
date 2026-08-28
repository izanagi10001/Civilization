package controller;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.generator.MapGenerator;
import model.generator.MapGenerationSettings;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.random.DeterministicRandom;
import model.random.RandomSource;
import model.units.*;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.factory.NeutralTribeGenerator;
import model.tribe.factory.TribeUnitFactory;
import model.trade.factory.NeutralTradingPostGenerator;
import model.generator.RiverGenerator;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

public final class GameInitializer {
    private final LongSupplier seedSupplier;
    private final MapGenerationSettings mapSettings;

    public GameInitializer() {
        this(() -> ThreadLocalRandom.current().nextLong(), MapGenerationSettings.STANDARD);
    }

    public GameInitializer(LongSupplier seedSupplier) {
        this(seedSupplier, MapGenerationSettings.STANDARD);
    }

    public GameInitializer(MapGenerationSettings mapSettings) {
        this(() -> ThreadLocalRandom.current().nextLong(), mapSettings);
    }

    public GameInitializer(LongSupplier seedSupplier, MapGenerationSettings mapSettings) {
        this.seedSupplier = Objects.requireNonNull(seedSupplier, "seedSupplier");
        this.mapSettings = Objects.requireNonNull(mapSettings, "mapSettings");
    }

    public GameState setupNewGame() {
        return setupNewGame(seedSupplier.getAsLong());
    }

    public GameState setupNewGame(long seed) {
        OwnerId playerId = OwnerId.create();
        RandomSource randomSource = new DeterministicRandom(seed);
        GameMap gameMap = new GameMap(new MapGenerator(randomSource, mapSettings).generateMap());
        new RiverGenerator(randomSource, mapSettings).populate(gameMap);
        Hex centerHex = gameMap.getHex(gameMap.getHeight() / 2, gameMap.getWidth() / 2);
        TownHall townHall = new TownHall(playerId, 100, 10);
        if (!townHall.placeOn(centerHex)) {
            throw new IllegalStateException("Could not place the town hall");
        }
        centerHex.setInsideBorder(true);
        townHall.getTreasury().addResource(ResourceType.FOOD, 50);
        townHall.getTreasury().addResource(ResourceType.WOOD, 50);
        townHall.getTreasury().addResource(ResourceType.STONE, 20);
        List<Unit> startingUnits = spawnInitialUnits(gameMap, centerHex, playerId);
        List<Tribe> tribes = new NeutralTribeGenerator(randomSource).generate(gameMap, centerHex);
        new NeutralTradingPostGenerator(randomSource).generate(gameMap, centerHex, tribes);
        startingUnits.addAll(spawnTribeGuardians(tribes));
        for (Hex h : HexUtils.getNeighbors(centerHex.getRow(), centerHex.getCol(), gameMap.getGrid())) h.setInsideBorder(true);
        HexUtils.revealFogOfWar(centerHex, 3, gameMap.getGrid());
        return new GameState(gameMap, playerId, randomSource, townHall, startingUnits, tribes);
    }
    private List<Unit> spawnInitialUnits(GameMap gameMap, Hex centerHex, OwnerId playerId) {
        List<Unit> units = new ArrayList<>();
        List<Hex> avHexes = HexUtils.getNeighbors(centerHex.getRow(), centerHex.getCol(), gameMap.getGrid());
        avHexes.removeIf(hex -> hex == centerHex || !hex.getTerrainType().isBuildableLand());
        Unit[] unitsToSpawn = {
                new Builder(playerId, null),
                new Builder(playerId, null),
                new Worker(playerId, null),
                new Worker(playerId, null),
                new Explorer(playerId, null)
        };
        int idx = 0;
        for (Unit u : unitsToSpawn) {
            if (idx < avHexes.size()) {
                Hex t = avHexes.get(idx);
                if (!u.placeAt(t)) continue;
                units.add(u);
                idx++;
            }
        }
        if (units.size() != unitsToSpawn.length) {
            throw new IllegalStateException("Starting territory cannot accommodate the five starting units");
        }
        return units;
    }

    private List<Unit> spawnTribeGuardians(List<Tribe> tribes) {
        List<Unit> guardians = new ArrayList<>();
        for (Tribe tribe : tribes) {
            int initialCount = tribe.getType() == TribeType.WARRIOR ? 2 : 1;
            for (int sequence = 1; sequence <= initialCount; sequence++) {
                try {
                    guardians.add(TribeUnitFactory.createGuardian(tribe, tribe.getCampHex(), sequence));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return guardians;
    }
}

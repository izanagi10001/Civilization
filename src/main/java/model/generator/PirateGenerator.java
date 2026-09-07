package model.generator;

import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;
import model.units.Pirate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class PirateGenerator {
    private static final int MINIMUM_START_DISTANCE = 9;

    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public PirateGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public List<Pirate> generate(GameMap gameMap, Hex townHex) {
        Objects.requireNonNull(gameMap, "gameMap");
        Objects.requireNonNull(townHex, "townHex");
        List<Hex> candidates = new ArrayList<>(gameMap.getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .filter(hex -> HexUtils.distance(gameMap, townHex, hex) >= MINIMUM_START_DISTANCE)
                .filter(hex -> !hex.hasUnits())
                .toList());
        List<Pirate> pirates = new ArrayList<>();
        OwnerId pirateFaction = OwnerId.create();
        int desired = Math.max(1, settings.scaleFeatureCount(1));
        while (pirates.size() < desired && !candidates.isEmpty()) {
            Hex spawn = candidates.remove(randomSource.nextInt(candidates.size()));
            Pirate pirate = new Pirate(pirateFaction, spawn);
            pirates.add(pirate);
            candidates.removeIf(hex -> HexUtils.distance(gameMap, spawn, hex) < 5);
        }
        return List.copyOf(pirates);
    }
}

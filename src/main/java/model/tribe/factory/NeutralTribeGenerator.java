package model.tribe.factory;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;
import model.tribe.Tribe;
import model.tribe.TribeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class NeutralTribeGenerator {
    private static final int MINIMUM_TOWN_DISTANCE = 7;
    private static final int MINIMUM_CAMP_DISTANCE = 5;

    private final RandomSource randomSource;

    public NeutralTribeGenerator(RandomSource randomSource) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
    }

    public List<Tribe> generate(GameMap gameMap, Hex townHex) {
        Objects.requireNonNull(gameMap, "gameMap");
        Objects.requireNonNull(townHex, "townHex");
        List<Tribe> tribes = new ArrayList<>();
        int sequence = 1;
        for (TribeType type : TribeType.values()) {
            List<Hex> candidates = gameMap.getAllHexes().stream()
                    .filter(hex -> isEligible(gameMap, townHex, tribes, hex, type))
                    .toList();
            if (candidates.isEmpty()) continue;
            Hex selected = candidates.get(randomSource.nextInt(candidates.size()));
            tribes.add(TribeFactory.create(type, selected, sequence++));
        }
        return List.copyOf(tribes);
    }

    private boolean isEligible(GameMap gameMap, Hex townHex, List<Tribe> tribes, Hex hex, TribeType type) {
        if (hex == null || hex.getBuilding() != null || HexUtils.distance(gameMap, townHex, hex) < MINIMUM_TOWN_DISTANCE) {
            return false;
        }
        if (tribes.stream().anyMatch(tribe -> HexUtils.distance(gameMap, tribe.getCampHex(), hex)
                < MINIMUM_CAMP_DISTANCE)) return false;
        return switch (type) {
            case FARMER -> hex.getTerrainType() == TerrainType.PLAINS
                    || hex.getTerrainType() == TerrainType.GRASSLAND;
            case MOUNTAIN -> hex.getTerrainType() == TerrainType.MOUNTAIN;
            case COASTAL -> isNearMapEdge(gameMap, hex) && hex.getTerrainType() != TerrainType.MOUNTAIN;
            case TRADER -> hex.getTerrainType() == TerrainType.PLAINS;
            case WARRIOR -> hex.getTerrainType() != TerrainType.MOUNTAIN;
        };
    }

    private boolean isNearMapEdge(GameMap gameMap, Hex hex) {
        return hex.getRow() <= 2 || hex.getCol() <= 2
                || hex.getRow() >= gameMap.getHeight() - 3
                || hex.getCol() >= gameMap.getWidth() - 3;
    }
}

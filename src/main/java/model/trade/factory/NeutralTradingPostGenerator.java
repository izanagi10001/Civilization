package model.trade.factory;

import model.buildings.TradingPost;
import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;
import model.tribe.Tribe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class NeutralTradingPostGenerator {
    private static final int MINIMUM_TOWN_DISTANCE = 5;
    private static final int MINIMUM_TARGET_DISTANCE = 4;

    private final RandomSource randomSource;

    public NeutralTradingPostGenerator(RandomSource randomSource) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
    }

    public List<TradingPost> generate(GameMap gameMap, Hex townHex, List<Tribe> tribes) {
        Objects.requireNonNull(gameMap, "gameMap");
        Objects.requireNonNull(townHex, "townHex");
        Objects.requireNonNull(tribes, "tribes");
        List<TradingPost> posts = new ArrayList<>();
        int targetCount = Math.max(2, gameMap.getHeight() * gameMap.getWidth() / 256);
        while (posts.size() < targetCount) {
            List<Hex> candidates = gameMap.getAllHexes().stream()
                    .filter(hex -> isEligible(gameMap, townHex, tribes, posts, hex))
                    .toList();
            if (candidates.isEmpty()) break;
            Hex selected = candidates.get(randomSource.nextInt(candidates.size()));
            TradingPost post = new TradingPost(OwnerId.create());
            if (post.placeOn(selected)) posts.add(post);
        }
        return List.copyOf(posts);
    }

    private boolean isEligible(GameMap gameMap, Hex townHex, List<Tribe> tribes,
                               List<TradingPost> posts, Hex hex) {
        if (hex == null || hex.getBuilding() != null || hex.getTerrainType() == TerrainType.MOUNTAIN
                || HexUtils.distance(gameMap, townHex, hex) < MINIMUM_TOWN_DISTANCE) return false;
        if (tribes.stream().anyMatch(tribe -> HexUtils.distance(gameMap, tribe.getCampHex(), hex)
                < MINIMUM_TARGET_DISTANCE)) return false;
        return posts.stream().noneMatch(post -> HexUtils.distance(gameMap, post.getCurrentHex(), hex)
                < MINIMUM_TARGET_DISTANCE);
    }
}

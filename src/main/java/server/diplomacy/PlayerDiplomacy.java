package server.diplomacy;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerDiplomacy implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final LinkedHashSet<OwnerId> players;
    private final ConcurrentHashMap<PlayerRelationKey, PlayerRelationStatus> relations = new ConcurrentHashMap<>();

    public PlayerDiplomacy(List<OwnerId> players) {
        this.players = new LinkedHashSet<>(Objects.requireNonNull(players, "players"));
        if (this.players.size() < 2) throw new IllegalArgumentException("diplomacy requires at least two players");
    }

    public PlayerRelationStatus relation(OwnerId first, OwnerId second) {
        requirePlayer(first);
        requirePlayer(second);
        if (first.equals(second)) return PlayerRelationStatus.ALLIED;
        return relations.getOrDefault(new PlayerRelationKey(first, second), PlayerRelationStatus.NEUTRAL);
    }

    public boolean declareWar(OwnerId declarer, OwnerId target) {
        requireDistinctPlayers(declarer, target);
        PlayerRelationKey key = new PlayerRelationKey(declarer, target);
        return relations.put(key, PlayerRelationStatus.ENEMY) != PlayerRelationStatus.ENEMY;
    }

    public boolean areEnemies(OwnerId first, OwnerId second) {
        return relation(first, second) == PlayerRelationStatus.ENEMY;
    }

    public Map<String, PlayerRelationStatus> relationsFor(OwnerId viewer) {
        requirePlayer(viewer);
        java.util.LinkedHashMap<String, PlayerRelationStatus> result = new java.util.LinkedHashMap<>();
        for (OwnerId player : players) {
            if (!player.equals(viewer)) result.put(player.toString(), relation(viewer, player));
        }
        return Map.copyOf(result);
    }

    private void requireDistinctPlayers(OwnerId first, OwnerId second) {
        requirePlayer(first);
        requirePlayer(second);
        if (first.equals(second)) throw new IllegalArgumentException("a player cannot target itself");
    }

    private void requirePlayer(OwnerId playerId) {
        if (!players.contains(Objects.requireNonNull(playerId, "playerId"))) {
            throw new IllegalArgumentException("player is not part of this match");
        }
    }
}

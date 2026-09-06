package server.game;

import model.climate.MapPosition;
import model.entity.OwnerId;
import model.game.GameState;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public final class MatchPlayer implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final OwnerId playerId;
    private final String username;
    private final Instant createdAt;
    private final GameState gameState;
    private final LinkedHashSet<MapPosition> exploredHexes = new LinkedHashSet<>();

    public MatchPlayer(OwnerId playerId, String username, Instant createdAt, GameState gameState) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.username = requireText(username, "username");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.gameState = Objects.requireNonNull(gameState, "gameState");
        if (!gameState.getPlayerId().equals(playerId)) {
            throw new IllegalArgumentException("player and game state ownership differ");
        }
    }

    public void remember(Set<MapPosition> positions) {
        exploredHexes.addAll(Objects.requireNonNull(positions, "positions"));
    }

    public boolean hasExplored(MapPosition position) {
        return exploredHexes.contains(Objects.requireNonNull(position, "position"));
    }

    public OwnerId playerId() {
        return playerId;
    }

    public String username() {
        return username;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public GameState gameState() {
        return gameState;
    }

    public Set<MapPosition> exploredHexes() {
        return Set.copyOf(exploredHexes);
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}

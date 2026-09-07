package server.game;

import model.climate.MapPosition;
import model.entity.OwnerId;
import model.game.GameState;
import model.item.PlayerItemInventory;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.time.Duration;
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
    private boolean connected;
    private Instant disconnectedAt;
    private Instant reconnectDeadline;
    private PlayerItemInventory itemInventory;

    public MatchPlayer(OwnerId playerId, String username, Instant createdAt, GameState gameState) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.username = requireText(username, "username");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.gameState = Objects.requireNonNull(gameState, "gameState");
        if (!gameState.getPlayerId().equals(playerId)) {
            throw new IllegalArgumentException("player and game state ownership differ");
        }
        itemInventory = new PlayerItemInventory(playerId, createdAt);
        connected = true;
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

    public PlayerItemInventory itemInventory() {
        return Objects.requireNonNull(itemInventory, "itemInventory");
    }

    public Set<MapPosition> exploredHexes() {
        return Set.copyOf(exploredHexes);
    }

    public boolean disconnect(Instant occurredAt, Duration gracePeriod) {
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(gracePeriod, "gracePeriod");
        if (gracePeriod.isNegative() || gracePeriod.isZero()) {
            throw new IllegalArgumentException("gracePeriod must be positive");
        }
        if (!connected) return false;
        connected = false;
        disconnectedAt = occurredAt;
        reconnectDeadline = occurredAt.plus(gracePeriod);
        return true;
    }

    public boolean reconnect() {
        if (connected) return false;
        connected = true;
        disconnectedAt = null;
        reconnectDeadline = null;
        return true;
    }

    public boolean reconnectWindowExpired(Instant now) {
        return !connected && reconnectDeadline != null
                && !Objects.requireNonNull(now, "now").isBefore(reconnectDeadline);
    }

    public boolean connected() {
        return connected;
    }

    public java.util.Optional<Instant> disconnectedAt() {
        return java.util.Optional.ofNullable(disconnectedAt);
    }

    public java.util.Optional<Instant> reconnectDeadline() {
        return java.util.Optional.ofNullable(reconnectDeadline);
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (disconnectedAt == null) connected = true;
        if (itemInventory == null) {
            itemInventory = PlayerItemInventory.restoreLegacy(playerId, createdAt);
        }
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}

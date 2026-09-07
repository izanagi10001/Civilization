package server.diplomacy;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerDiplomacy implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final LinkedHashSet<OwnerId> players;
    private final ConcurrentHashMap<PlayerRelationKey, PlayerRelationStatus> relations = new ConcurrentHashMap<>();
    private ConcurrentHashMap<AllianceRequestId, AllianceRequest> allianceRequests = new ConcurrentHashMap<>();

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

    public synchronized boolean declareWar(OwnerId declarer, OwnerId target) {
        requireDistinctPlayers(declarer, target);
        PlayerRelationKey key = new PlayerRelationKey(declarer, target);
        allianceRequests.values().removeIf(request -> request.isBetween(declarer, target));
        return relations.put(key, PlayerRelationStatus.ENEMY) != PlayerRelationStatus.ENEMY;
    }

    public synchronized void requestAlliance(AllianceRequest request) {
        AllianceRequest value = Objects.requireNonNull(request, "request");
        requireDistinctPlayers(value.requesterId(), value.recipientId());
        if (relation(value.requesterId(), value.recipientId()) == PlayerRelationStatus.ALLIED) {
            throw new IllegalStateException("players are already allied");
        }
        if (hasPendingAllianceBetween(value.requesterId(), value.recipientId())) {
            throw new IllegalStateException("an alliance request is already pending between these players");
        }
        if (allianceRequests.putIfAbsent(value.id(), value) != null) {
            throw new IllegalStateException("duplicate alliance request identifier");
        }
    }

    public synchronized boolean acceptAlliance(AllianceRequestId requestId, OwnerId recipient) {
        AllianceRequest request = requireRequestForRecipient(requestId, recipient);
        if (!allianceRequests.remove(request.id(), request)) {
            throw new IllegalStateException("alliance request changed while accepting it");
        }
        return relations.put(new PlayerRelationKey(request.requesterId(), request.recipientId()),
                PlayerRelationStatus.ALLIED) != PlayerRelationStatus.ALLIED;
    }

    public synchronized void rejectAlliance(AllianceRequestId requestId, OwnerId recipient) {
        AllianceRequest request = requireRequestForRecipient(requestId, recipient);
        if (!allianceRequests.remove(request.id(), request)) {
            throw new IllegalStateException("alliance request changed while rejecting it");
        }
    }

    public synchronized boolean breakAlliance(OwnerId actor, OwnerId other) {
        requireDistinctPlayers(actor, other);
        PlayerRelationKey key = new PlayerRelationKey(actor, other);
        if (relations.getOrDefault(key, PlayerRelationStatus.NEUTRAL) != PlayerRelationStatus.ALLIED) {
            return false;
        }
        relations.put(key, PlayerRelationStatus.NEUTRAL);
        return true;
    }

    public Optional<AllianceRequest> allianceRequest(AllianceRequestId requestId) {
        return Optional.ofNullable(allianceRequests.get(Objects.requireNonNull(requestId, "requestId")));
    }

    public boolean hasPendingAllianceBetween(OwnerId first, OwnerId second) {
        requireDistinctPlayers(first, second);
        return allianceRequests.values().stream().anyMatch(request -> request.isBetween(first, second));
    }

    public List<AllianceRequest> allianceRequestsFor(OwnerId viewer) {
        requirePlayer(viewer);
        return allianceRequests.values().stream().filter(request -> request.involves(viewer))
                .sorted(Comparator.comparing(AllianceRequest::createdAt)
                        .thenComparing(request -> request.id().toString()))
                .toList();
    }

    public boolean areEnemies(OwnerId first, OwnerId second) {
        return relation(first, second) == PlayerRelationStatus.ENEMY;
    }

    public boolean areAllied(OwnerId first, OwnerId second) {
        return !first.equals(second) && relation(first, second) == PlayerRelationStatus.ALLIED;
    }

    public List<OwnerId> alliesOf(OwnerId viewer) {
        requirePlayer(viewer);
        return players.stream().filter(player -> !player.equals(viewer) && areAllied(viewer, player))
                .toList();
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

    private AllianceRequest requireRequestForRecipient(AllianceRequestId requestId, OwnerId recipient) {
        requirePlayer(recipient);
        AllianceRequest request = allianceRequest(requestId)
                .orElseThrow(() -> new IllegalArgumentException("alliance request does not exist"));
        if (!request.recipientId().equals(recipient)) {
            throw new IllegalArgumentException("only the recipient can answer an alliance request");
        }
        return request;
    }

    private void requirePlayer(OwnerId playerId) {
        if (!players.contains(Objects.requireNonNull(playerId, "playerId"))) {
            throw new IllegalArgumentException("player is not part of this match");
        }
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (allianceRequests == null) allianceRequests = new ConcurrentHashMap<>();
    }
}

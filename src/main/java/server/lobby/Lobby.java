package server.lobby;

import model.entity.OwnerId;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class Lobby {
    private final LobbyId id;
    private final Instant createdAt;
    private final LobbyConfiguration configuration;
    private final LinkedHashMap<OwnerId, LobbyMember> members = new LinkedHashMap<>();
    private OwnerId hostPlayerId;
    private String selectedMapId;
    private LobbyStatus status = LobbyStatus.WAITING;
    private long revision = 1;

    Lobby(
            LobbyId id,
            LobbyConfiguration configuration,
            OwnerId creator,
            String username,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        hostPlayerId = Objects.requireNonNull(creator, "creator");
        members.put(creator, new LobbyMember(creator, username, createdAt));
    }

    synchronized LobbyChange created() {
        return change("LOBBY_CREATED", true);
    }

    synchronized LobbyChange join(OwnerId playerId, String username, Instant joinedAt) {
        requireWaiting();
        Objects.requireNonNull(playerId, "playerId");
        if (members.containsKey(playerId)) {
            throw new LobbyException(LobbyErrorCode.ALREADY_IN_LOBBY,
                    "Player is already a member of this lobby.");
        }
        if (members.size() >= configuration.maximumPlayers()) {
            throw new LobbyException(LobbyErrorCode.LOBBY_FULL, "Lobby is full.",
                    Map.of("maximumPlayers", String.valueOf(configuration.maximumPlayers())));
        }
        LobbyMember member = new LobbyMember(playerId, username, joinedAt);
        String canonicalUsername = canonicalUsername(member.username());
        if (members.values().stream().map(LobbyMember::username).map(Lobby::canonicalUsername)
                .anyMatch(canonicalUsername::equals)) {
            throw new LobbyException(LobbyErrorCode.USERNAME_TAKEN,
                    "Username is already used in this lobby.", Map.of("username", member.username()));
        }
        members.put(playerId, member);
        advanceRevision();
        return change("LOBBY_JOINED", true);
    }

    synchronized LobbyChange setReady(OwnerId playerId, boolean ready) {
        requireWaiting();
        LobbyMember member = requireMember(playerId);
        boolean changed = member.setReady(ready);
        if (changed) advanceRevision();
        return change(ready ? "PLAYER_READY" : "PLAYER_NOT_READY", changed);
    }

    synchronized LobbyChange selectMap(OwnerId playerId, String mapId) {
        requireWaiting();
        requireHost(playerId);
        String selected = Objects.requireNonNull(mapId, "mapId").trim();
        if (!configuration.supportsMap(selected)) {
            throw new LobbyException(LobbyErrorCode.MAP_NOT_AVAILABLE,
                    "Selected map is not available.", Map.of("mapId", selected));
        }
        if (selected.equals(selectedMapId)) return change("MAP_SELECTED", false);
        selectedMapId = selected;
        members.values().forEach(member -> member.setReady(false));
        advanceRevision();
        return change("MAP_SELECTED", true);
    }

    synchronized LobbyChange start(OwnerId playerId) {
        requireWaiting();
        requireHost(playerId);
        if (selectedMapId == null) {
            throw new LobbyException(LobbyErrorCode.MAP_NOT_SELECTED,
                    "Host must select a map before starting the game.");
        }
        if (members.size() < configuration.minimumPlayers()) {
            throw new LobbyException(LobbyErrorCode.NOT_ENOUGH_PLAYERS,
                    "Lobby does not contain enough players to start.",
                    Map.of("minimumPlayers", String.valueOf(configuration.minimumPlayers()),
                            "currentPlayers", String.valueOf(members.size())));
        }
        List<String> unready = members.values().stream().filter(member -> !member.ready())
                .map(LobbyMember::username).toList();
        if (!unready.isEmpty()) {
            throw new LobbyException(LobbyErrorCode.PLAYERS_NOT_READY,
                    "Every lobby member must be ready before the game starts.",
                    Map.of("unreadyPlayers", String.join(",", unready)));
        }
        status = LobbyStatus.STARTED;
        advanceRevision();
        return change("LOBBY_STARTED", true);
    }

    synchronized LobbyChange leave(OwnerId playerId) {
        requireWaiting();
        requireMember(playerId);
        members.remove(playerId);
        if (playerId.equals(hostPlayerId) && !members.isEmpty()) {
            hostPlayerId = members.keySet().iterator().next();
        }
        advanceRevision();
        Optional<LobbySnapshot> current = members.isEmpty() ? Optional.empty() : Optional.of(snapshotInternal());
        List<OwnerId> recipients = members.keySet().stream().toList();
        return new LobbyChange(id, revision, "LOBBY_LEFT", true, current, recipients);
    }

    synchronized LobbySnapshot snapshot() {
        return snapshotInternal();
    }

    synchronized LobbyStatus status() {
        return status;
    }

    private LobbyChange change(String resultCode, boolean changed) {
        LobbySnapshot snapshot = snapshotInternal();
        return new LobbyChange(id, revision, resultCode, changed, Optional.of(snapshot),
                snapshot.members().stream().map(LobbyMemberSnapshot::playerId).toList());
    }

    private LobbySnapshot snapshotInternal() {
        List<LobbyMemberSnapshot> snapshots = members.values().stream()
                .map(member -> member.snapshot(member.playerId().equals(hostPlayerId))).toList();
        return new LobbySnapshot(id, createdAt, revision, status, hostPlayerId,
                Optional.ofNullable(selectedMapId), snapshots);
    }

    private LobbyMember requireMember(OwnerId playerId) {
        LobbyMember member = members.get(Objects.requireNonNull(playerId, "playerId"));
        if (member == null) {
            throw new LobbyException(LobbyErrorCode.NOT_A_LOBBY_MEMBER,
                    "Authenticated player is not a member of this lobby.");
        }
        return member;
    }

    private void requireHost(OwnerId playerId) {
        requireMember(playerId);
        if (!hostPlayerId.equals(playerId)) {
            throw new LobbyException(LobbyErrorCode.HOST_ONLY,
                    "Only the lobby host can perform this action.");
        }
    }

    private void requireWaiting() {
        if (status != LobbyStatus.WAITING) {
            throw new LobbyException(LobbyErrorCode.LOBBY_ALREADY_STARTED,
                    "Lobby has already started and can no longer be changed.");
        }
    }

    private static String canonicalUsername(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    private void advanceRevision() {
        revision = Math.incrementExact(revision);
    }
}

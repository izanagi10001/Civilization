package server.lobby;

import model.entity.OwnerId;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class LobbyDirectory {
    private final Object membershipMonitor = new Object();
    private final LobbyConfiguration configuration;
    private final Clock clock;
    private final Supplier<UUID> identifiers;
    private final ConcurrentHashMap<LobbyId, Lobby> lobbies = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<OwnerId, LobbyId> memberships = new ConcurrentHashMap<>();

    public LobbyDirectory(LobbyConfiguration configuration) {
        this(configuration, Clock.systemUTC(), UUID::randomUUID);
    }

    public LobbyDirectory(LobbyConfiguration configuration, Clock clock, Supplier<UUID> identifiers) {
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public LobbyChange create(OwnerId playerId, String username) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (membershipMonitor) {
            requireNoMembership(playerId);
            LobbyId lobbyId = nextAvailableId();
            Lobby lobby = new Lobby(lobbyId, configuration, playerId, username, clock.instant());
            lobbies.put(lobbyId, lobby);
            memberships.put(playerId, lobbyId);
            return lobby.created();
        }
    }

    public LobbyChange join(LobbyId lobbyId, OwnerId playerId, String username) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (membershipMonitor) {
            requireNoMembership(playerId);
            Lobby lobby = requireLobby(lobbyId);
            LobbyChange change = lobby.join(playerId, username, clock.instant());
            memberships.put(playerId, lobbyId);
            return change;
        }
    }

    public LobbyChange setReady(LobbyId lobbyId, OwnerId playerId, boolean ready) {
        requireMembership(lobbyId, playerId);
        return requireLobby(lobbyId).setReady(playerId, ready);
    }

    public LobbyChange selectMap(LobbyId lobbyId, OwnerId playerId, String mapId) {
        requireMembership(lobbyId, playerId);
        return requireLobby(lobbyId).selectMap(playerId, mapId);
    }

    public LobbyChange start(LobbyId lobbyId, OwnerId playerId) {
        requireMembership(lobbyId, playerId);
        return requireLobby(lobbyId).start(playerId);
    }

    public LobbyChange leave(LobbyId lobbyId, OwnerId playerId) {
        synchronized (membershipMonitor) {
            requireMembership(lobbyId, playerId);
            Lobby lobby = requireLobby(lobbyId);
            LobbyChange change = lobby.leave(playerId);
            memberships.remove(playerId, lobbyId);
            if (change.snapshot().isEmpty()) lobbies.remove(lobbyId, lobby);
            return change;
        }
    }

    public Optional<LobbyChange> disconnect(OwnerId playerId) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (membershipMonitor) {
            LobbyId lobbyId = memberships.get(playerId);
            if (lobbyId == null) return Optional.empty();
            Lobby lobby = lobbies.get(lobbyId);
            if (lobby == null) {
                memberships.remove(playerId, lobbyId);
                return Optional.empty();
            }
            if (lobby.status() == LobbyStatus.STARTED) return Optional.empty();
            LobbyChange change = lobby.leave(playerId);
            memberships.remove(playerId, lobbyId);
            if (change.snapshot().isEmpty()) lobbies.remove(lobbyId, lobby);
            return Optional.of(change);
        }
    }

    public Optional<LobbyId> lobbyOf(OwnerId playerId) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (membershipMonitor) {
            return Optional.ofNullable(memberships.get(playerId));
        }
    }

    public Optional<LobbySnapshot> snapshot(LobbyId lobbyId) {
        Objects.requireNonNull(lobbyId, "lobbyId");
        synchronized (membershipMonitor) {
            Lobby lobby = lobbies.get(lobbyId);
            return lobby == null ? Optional.empty() : Optional.of(lobby.snapshot());
        }
    }

    public List<LobbySnapshot> waitingLobbies() {
        synchronized (membershipMonitor) {
            return lobbies.values().stream().filter(lobby -> lobby.status() == LobbyStatus.WAITING)
                    .map(Lobby::snapshot)
                    .sorted(Comparator.comparing(LobbySnapshot::createdAt)
                            .thenComparing(snapshot -> snapshot.id().toString()))
                    .toList();
        }
    }

    public int lobbyCount() {
        synchronized (membershipMonitor) {
            return lobbies.size();
        }
    }

    public LobbyConfiguration configuration() {
        return configuration;
    }

    private LobbyId nextAvailableId() {
        LobbyId id;
        do {
            id = new LobbyId(Objects.requireNonNull(identifiers.get(), "generated lobby identifier"));
        } while (lobbies.containsKey(id));
        return id;
    }

    private Lobby requireLobby(LobbyId lobbyId) {
        Lobby lobby = lobbies.get(Objects.requireNonNull(lobbyId, "lobbyId"));
        if (lobby == null) {
            throw new LobbyException(LobbyErrorCode.LOBBY_NOT_FOUND, "Lobby does not exist.",
                    java.util.Map.of("lobbyId", lobbyId.toString()));
        }
        return lobby;
    }

    private void requireNoMembership(OwnerId playerId) {
        LobbyId existing = memberships.get(playerId);
        if (existing != null) {
            throw new LobbyException(LobbyErrorCode.ALREADY_IN_LOBBY,
                    "Player is already a member of a lobby.",
                    java.util.Map.of("lobbyId", existing.toString()));
        }
    }

    private void requireMembership(LobbyId lobbyId, OwnerId playerId) {
        Objects.requireNonNull(lobbyId, "lobbyId");
        Objects.requireNonNull(playerId, "playerId");
        LobbyId membership = memberships.get(playerId);
        if (!lobbyId.equals(membership)) {
            throw new LobbyException(LobbyErrorCode.NOT_A_LOBBY_MEMBER,
                    "Authenticated player is not a member of this lobby.",
                    java.util.Map.of("lobbyId", lobbyId.toString()));
        }
    }
}

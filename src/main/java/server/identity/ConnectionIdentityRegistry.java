package server.identity;

import model.entity.OwnerId;
import server.network.ConnectionId;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class ConnectionIdentityRegistry {
    private final Object identityMonitor = new Object();
    private final Clock clock;
    private final ConcurrentHashMap<ConnectionId, ConnectionIdentity> byConnection = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<OwnerId, ConnectionId> byPlayer = new ConcurrentHashMap<>();

    public ConnectionIdentityRegistry() {
        this(Clock.systemUTC());
    }

    public ConnectionIdentityRegistry(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ConnectionIdentity authenticate(ConnectionId connectionId, OwnerId playerId) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(playerId, "playerId");
        synchronized (identityMonitor) {
            ConnectionIdentity existing = byConnection.get(connectionId);
            if (existing != null) {
                if (existing.playerId().equals(playerId)) return existing;
                throw new IllegalStateException("connection is already authenticated as another player");
            }
            ConnectionId occupied = byPlayer.get(playerId);
            if (occupied != null) {
                throw new IllegalStateException("player already has an authenticated connection");
            }
            ConnectionIdentity identity = new ConnectionIdentity(connectionId, playerId, clock.instant());
            byConnection.put(connectionId, identity);
            byPlayer.put(playerId, connectionId);
            return identity;
        }
    }

    public Optional<ConnectionIdentity> find(ConnectionId connectionId) {
        return Optional.ofNullable(byConnection.get(Objects.requireNonNull(connectionId, "connectionId")));
    }

    public Optional<ConnectionId> connectionFor(OwnerId playerId) {
        return Optional.ofNullable(byPlayer.get(Objects.requireNonNull(playerId, "playerId")));
    }

    public boolean isCurrent(ConnectionIdentity identity) {
        Objects.requireNonNull(identity, "identity");
        synchronized (identityMonitor) {
            return identity.equals(byConnection.get(identity.connectionId()))
                    && identity.connectionId().equals(byPlayer.get(identity.playerId()));
        }
    }

    public Optional<ConnectionIdentity> revoke(ConnectionId connectionId) {
        Objects.requireNonNull(connectionId, "connectionId");
        synchronized (identityMonitor) {
            ConnectionIdentity removed = byConnection.remove(connectionId);
            if (removed != null) byPlayer.remove(removed.playerId(), connectionId);
            return Optional.ofNullable(removed);
        }
    }

    public ConnectionIdentity reauthenticate(ConnectionId connectionId, OwnerId playerId) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(playerId, "playerId");
        synchronized (identityMonitor) {
            ConnectionIdentity current = byConnection.get(connectionId);
            if (current == null) throw new IllegalStateException("connection is not authenticated");
            ConnectionId occupied = byPlayer.get(playerId);
            if (occupied != null && !occupied.equals(connectionId)) {
                throw new IllegalStateException("player already has an authenticated connection");
            }
            if (current.playerId().equals(playerId)) return current;
            byPlayer.remove(current.playerId(), connectionId);
            ConnectionIdentity replacement = new ConnectionIdentity(connectionId, playerId, clock.instant());
            byConnection.put(connectionId, replacement);
            byPlayer.put(playerId, connectionId);
            return replacement;
        }
    }

    public ConnectionIdentity resumeDisconnected(ConnectionId connectionId, OwnerId playerId) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(playerId, "playerId");
        synchronized (identityMonitor) {
            ConnectionIdentity temporary = byConnection.get(connectionId);
            if (temporary == null) throw new IllegalStateException("connection is not authenticated");
            ConnectionId displaced = byPlayer.get(playerId);
            if (displaced != null && !displaced.equals(connectionId)) byConnection.remove(displaced);
            byPlayer.remove(temporary.playerId(), connectionId);
            ConnectionIdentity replacement = new ConnectionIdentity(connectionId, playerId, clock.instant());
            byConnection.put(connectionId, replacement);
            byPlayer.put(playerId, connectionId);
            return replacement;
        }
    }

    public int size() {
        return byConnection.size();
    }

    public List<ConnectionIdentity> identities() {
        return List.copyOf(byConnection.values());
    }
}

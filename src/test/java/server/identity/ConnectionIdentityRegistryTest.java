package server.identity;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import server.network.ConnectionCloseReason;
import server.network.ConnectionId;
import server.network.ConnectionInfo;
import server.network.ConnectionTermination;
import server.network.IdentityLifecycleListener;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionIdentityRegistryTest {
    private static final Instant NOW = Instant.parse("2026-09-04T12:00:00Z");

    @Test
    void authenticationIsServerOwnedIdempotentAndOneToOne() {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry(
                Clock.fixed(NOW, ZoneOffset.UTC));
        ConnectionId connection = ConnectionId.create();
        OwnerId player = OwnerId.create();

        ConnectionIdentity first = identities.authenticate(connection, player);
        ConnectionIdentity repeated = identities.authenticate(connection, player);

        assertSame(first, repeated);
        assertEquals(NOW, first.authenticatedAt());
        assertEquals(connection, identities.connectionFor(player).orElseThrow());
        assertTrue(identities.isCurrent(first));
        assertThrows(IllegalStateException.class,
                () -> identities.authenticate(connection, OwnerId.create()));
        assertThrows(IllegalStateException.class,
                () -> identities.authenticate(ConnectionId.create(), player));
    }

    @Test
    void disconnectRevokesBothIdentityIndexes() {
        ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        ConnectionId connection = ConnectionId.create();
        OwnerId player = OwnerId.create();
        identities.authenticate(connection, player);
        IdentityLifecycleListener lifecycle = new IdentityLifecycleListener(identities);

        lifecycle.onClientDisconnected(
                new ConnectionInfo(connection, NOW, "loopback"),
                new ConnectionTermination(ConnectionCloseReason.REMOTE_CLOSED, "closed"));

        assertTrue(identities.find(connection).isEmpty());
        assertTrue(identities.connectionFor(player).isEmpty());
        assertEquals(0, identities.size());
    }
}

package server.session;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerSessionRegistryTest {
    @Test
    void stableCredentialAuthenticatesOnlyItsOwnerAndExactToken() {
        AtomicInteger sequence = new AtomicInteger();
        PlayerSessionRegistry sessions = new PlayerSessionRegistry(
                Clock.fixed(Instant.parse("2026-09-06T12:00:00Z"), ZoneOffset.UTC),
                () -> "secure-reconnect-token-value-00000" + sequence.incrementAndGet());
        OwnerId player = OwnerId.create();
        OwnerId attacker = OwnerId.create();

        SessionCredential first = sessions.issue(player);
        SessionCredential second = sessions.issue(player);

        assertEquals(first, second);
        assertTrue(sessions.authenticate(player, first.token()).isPresent());
        assertTrue(sessions.authenticate(player, first.token() + "x").isEmpty());
        assertTrue(sessions.authenticate(attacker, first.token()).isEmpty());
        assertNotEquals(player, attacker);
    }

    @Test
    void revokedCredentialCannotResumeAPlayer() {
        PlayerSessionRegistry sessions = new PlayerSessionRegistry(Clock.systemUTC(),
                () -> "secure-reconnect-token-value-000001");
        OwnerId player = OwnerId.create();
        String token = sessions.issue(player).token();

        sessions.revoke(player);

        assertTrue(sessions.authenticate(player, token).isEmpty());
    }
}

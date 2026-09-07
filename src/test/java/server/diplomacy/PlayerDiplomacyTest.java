package server.diplomacy;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerDiplomacyTest {
    @Test
    void playersBeginNeutralAndWarIsSymmetricAndIdempotent() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        PlayerDiplomacy diplomacy = new PlayerDiplomacy(List.of(first, second));

        assertEquals(PlayerRelationStatus.NEUTRAL, diplomacy.relation(first, second));
        assertTrue(diplomacy.declareWar(first, second));
        assertEquals(PlayerRelationStatus.ENEMY, diplomacy.relation(first, second));
        assertEquals(PlayerRelationStatus.ENEMY, diplomacy.relation(second, first));
        assertFalse(diplomacy.declareWar(second, first));
    }

    @Test
    void selfAndUnknownTargetsCannotMutateRelations() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        PlayerDiplomacy diplomacy = new PlayerDiplomacy(List.of(first, second));

        assertEquals(PlayerRelationStatus.ALLIED, diplomacy.relation(first, first));
        assertThrows(IllegalArgumentException.class, () -> diplomacy.declareWar(first, first));
        assertThrows(IllegalArgumentException.class,
                () -> diplomacy.declareWar(first, OwnerId.create()));
    }

    @Test
    void allianceRequiresAUniqueRequestAndOnlyItsRecipientCanAccept() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        PlayerDiplomacy diplomacy = new PlayerDiplomacy(List.of(first, second));
        AllianceRequest request = request(first, second, "request-one");

        diplomacy.requestAlliance(request);

        assertTrue(diplomacy.hasPendingAllianceBetween(second, first));
        assertThrows(IllegalStateException.class, () -> diplomacy.requestAlliance(
                request(second, first, "request-two")));
        assertThrows(IllegalArgumentException.class,
                () -> diplomacy.acceptAlliance(request.id(), first));
        assertTrue(diplomacy.acceptAlliance(request.id(), second));
        assertTrue(diplomacy.areAllied(first, second));
        assertFalse(diplomacy.allianceRequest(request.id()).isPresent());
    }

    @Test
    void rejectedRequestKeepsNeutralRelationAndWarClearsPendingRequests() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        PlayerDiplomacy diplomacy = new PlayerDiplomacy(List.of(first, second));
        AllianceRequest rejected = request(first, second, "request-rejected");
        diplomacy.requestAlliance(rejected);

        diplomacy.rejectAlliance(rejected.id(), second);

        assertEquals(PlayerRelationStatus.NEUTRAL, diplomacy.relation(first, second));
        AllianceRequest cancelled = request(first, second, "request-cancelled");
        diplomacy.requestAlliance(cancelled);
        assertTrue(diplomacy.declareWar(second, first));
        assertFalse(diplomacy.allianceRequest(cancelled.id()).isPresent());
        assertEquals(PlayerRelationStatus.ENEMY, diplomacy.relation(first, second));
    }

    @Test
    void eitherAllyCanBreakTheAllianceBackToNeutral() {
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        PlayerDiplomacy diplomacy = new PlayerDiplomacy(List.of(first, second));
        AllianceRequest request = request(first, second, "request-allied");
        diplomacy.requestAlliance(request);
        diplomacy.acceptAlliance(request.id(), second);

        assertTrue(diplomacy.breakAlliance(second, first));
        assertEquals(PlayerRelationStatus.NEUTRAL, diplomacy.relation(first, second));
        assertFalse(diplomacy.breakAlliance(first, second));
    }

    private static AllianceRequest request(OwnerId first, OwnerId second, String seed) {
        return new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes(seed.getBytes())),
                Instant.parse("2026-09-06T12:00:00Z"), first, second);
    }
}

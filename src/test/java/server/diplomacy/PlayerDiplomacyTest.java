package server.diplomacy;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;

import java.util.List;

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
}

package protocol.message;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StateUpdateBroadcastCapacityTest {
    @Test
    void filteredMapSnapshotsCanExceedTheSmallCommandMapLimit() {
        Map<String, String> state = entries(2_000);

        StateUpdateBroadcast broadcast = new StateUpdateBroadcast(1, "MATCH_STARTED", state);

        assertEquals(2_000, broadcast.visibleState().size());
    }

    @Test
    void oversizedStateSnapshotsAndCommandArgumentsRemainBounded() {
        assertThrows(IllegalArgumentException.class,
                () -> new StateUpdateBroadcast(1, "MATCH_STARTED", entries(20_001)));
        assertThrows(IllegalArgumentException.class,
                () -> new ActionRequest("MOVE_UNIT", entries(257)));
    }

    private static Map<String, String> entries(int count) {
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        for (int index = 0; index < count; index++) values.put("k" + index, "v");
        return values;
    }
}

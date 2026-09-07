package client.match;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record RemoteProductionState(
        int townHallLevel,
        String economySummary,
        List<RemoteActionOption> economyOptions,
        String inventoryId,
        Optional<Instant> inventoryCreatedAt,
        List<RemoteItemState> items,
        List<RemoteApothecaryState> apothecaries,
        List<RemoteActionOption> apothecaryOptions
) {
    public RemoteProductionState {
        economyOptions = List.copyOf(economyOptions);
        items = List.copyOf(items);
        apothecaries = List.copyOf(apothecaries);
        apothecaryOptions = List.copyOf(apothecaryOptions);
    }
}

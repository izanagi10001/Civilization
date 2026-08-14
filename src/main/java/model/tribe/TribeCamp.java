package model.tribe;

import model.buildings.Building;
import model.entity.EntityId;
import model.entity.OwnerId;

import java.io.Serial;
import java.util.Objects;

public final class TribeCamp extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId tribeId;

    public TribeCamp(OwnerId ownerId, EntityId tribeId, int maxHitPoints) {
        super(ownerId, 0, 1, null, 0, null, maxHitPoints, 0);
        this.tribeId = Objects.requireNonNull(tribeId, "tribeId");
    }

    @Override
    public int produceResources() {
        return 0;
    }

    public EntityId getTribeId() {
        return tribeId;
    }
}

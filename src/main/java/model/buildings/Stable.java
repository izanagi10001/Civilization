package model.buildings;

import model.entity.OwnerId;
import model.resources.ResourceType;

import java.io.Serial;

public final class Stable extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    public Stable(OwnerId ownerId) {
        super(ownerId, 0, 1, null, 0, ResourceType.FOOD, 120, 5);
    }

    @Override
    public int produceResources() {
        return 0;
    }
}

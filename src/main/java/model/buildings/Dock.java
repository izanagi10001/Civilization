package model.buildings;

import model.entity.OwnerId;
import model.resources.ResourceType;

import java.io.Serial;

public final class Dock extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    public Dock(OwnerId ownerId) {
        super(ownerId, 1, 2, null, 0, ResourceType.FOOD, 120, 5);
    }

    @Override
    public int produceResources() {
        return isActive() ? 2 : 0;
    }
}

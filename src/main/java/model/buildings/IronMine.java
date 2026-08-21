package model.buildings;

import model.entity.OwnerId;
import model.resources.ResourceType;

import java.io.Serial;

public final class IronMine extends ResourceBuilding {
    @Serial
    private static final long serialVersionUID = 1L;

    public IronMine(OwnerId ownerId) {
        super(ownerId, 2, 1, ResourceType.WOOD, 1, ResourceType.IRON, 2);
    }
}

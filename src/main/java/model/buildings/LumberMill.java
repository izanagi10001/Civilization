package model.buildings;

import model.entity.OwnerId;
import model.resources.ResourceType;

import java.io.Serial;

public final class LumberMill extends ResourceBuilding {
    @Serial
    private static final long serialVersionUID = 1L;

    public LumberMill(OwnerId ownerId) {
        super(ownerId, 2, 1, ResourceType.WOOD, 1, ResourceType.WOOD, 2);
    }
}

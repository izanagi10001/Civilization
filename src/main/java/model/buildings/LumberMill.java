package model.buildings;

import model.resources.ResourceType;

import java.io.Serial;

public final class LumberMill extends ResourceBuilding {
    @Serial
    private static final long serialVersionUID = 1L;

    public LumberMill() {
        super(2, 1, ResourceType.WOOD, 1, ResourceType.WOOD, 2);
    }
}

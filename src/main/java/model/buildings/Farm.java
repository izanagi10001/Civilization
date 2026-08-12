package model.buildings;

import model.resources.ResourceType;

import java.io.Serial;

public final class Farm extends ResourceBuilding {
    @Serial
    private static final long serialVersionUID = 1L;

    public Farm() {
        super(2, 1, ResourceType.WOOD, 1, ResourceType.FOOD, 3);
    }
}

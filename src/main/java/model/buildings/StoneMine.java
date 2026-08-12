package model.buildings;

import model.resources.ResourceType;

import java.io.Serial;

public final class StoneMine extends ResourceBuilding {
    @Serial
    private static final long serialVersionUID = 1L;

    public StoneMine() {
        super(2, 1, ResourceType.WOOD, 1, ResourceType.STONE, 2);
    }
}

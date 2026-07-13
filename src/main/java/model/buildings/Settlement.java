package model.buildings;

import model.resources.ResourceType;
import model.map.Hex;

public class Settlement extends Building {

    public Settlement(Hex currentHex) {
        super(currentHex, 0, 2, ResourceType.WOOD, 1, null);
    }

    @Override
    public void produceResources() {
    }
}
package model.buildings;

import model.entity.OwnerId;

import java.io.Serial;

public final class Outpost extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    public Outpost(OwnerId ownerId) {
        super(ownerId, 0, 2, null, 0, null, 100, 5);
    }

    @Override
    public int produceResources() {
        return 0;
    }
}

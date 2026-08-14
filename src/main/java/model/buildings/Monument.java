package model.buildings;

import model.entity.OwnerId;

import java.io.Serial;

public final class Monument extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int HAPPINESS_PER_TURN = 2;

    public Monument(OwnerId ownerId) {
        super(ownerId, 0, 2, null, 0, null, 140, 8);
    }

    @Override
    public int produceResources() {
        return 0;
    }
}

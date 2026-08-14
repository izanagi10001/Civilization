package model.buildings;

import model.entity.OwnerId;

import java.io.Serial;

public final class Bazaar extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    public Bazaar(OwnerId ownerId) {
        super(ownerId, 0, 1, null, 0, null, 120, 5);
    }

    @Override
    public int produceResources() {
        return 0;
    }
}

package model.buildings;

import model.entity.OwnerId;

import java.io.Serial;

public final class TradingPost extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    public TradingPost(OwnerId ownerId) {
        super(ownerId, 0, 1, null, 0, null, 100, 3);
    }

    @Override
    public int produceResources() {
        return 0;
    }
}

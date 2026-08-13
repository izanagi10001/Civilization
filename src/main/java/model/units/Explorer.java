package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class Explorer extends Unit {
    @Serial
    private static final long serialVersionUID = 1L;

    public Explorer(OwnerId ownerId, Hex startHex) {
        super(ownerId, 4, 3, startHex, 1);
    }
}

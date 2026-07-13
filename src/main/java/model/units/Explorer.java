package model.units;

import model.map.Hex;

public class Explorer extends Unit {

    public Explorer(Hex startHex) {
        super(4, 3, startHex, 1);
    }
}
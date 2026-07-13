package model.units;

import model.map.Hex;

public class Explorer extends Unit {

    public Explorer(int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep) {
        super(maxActionPoints, visionRadius, startHex, foodUpkeep);
    }
}
package model.units;

import model.entity.OwnerId;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;

import java.io.Serial;

public final class FishingBoat extends Unit {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final int FOOD_PER_TURN = 3;

    private int lastTurnYield;
    private int lastHarvestTurn = Integer.MIN_VALUE;

    public FishingBoat(OwnerId ownerId, Hex startHex) {
        super(ownerId, 3, 2, null, 1, 80);
        if (startHex != null && (startHex.getTerrainType() != TerrainType.SEA || !placeAt(startHex))) {
            throw new IllegalArgumentException("Fishing Boats must start on an available Sea hex");
        }
    }

    @Override
    public UnitDomain getDomain() {
        return UnitDomain.NAVAL;
    }

    public int harvestFish(int turn) {
        if (lastHarvestTurn == turn) return 0;
        lastHarvestTurn = turn;
        Hex hex = getCurrentHex();
        if (!isAlive() || hex == null || hex.getTerrainType() != TerrainType.SEA
                || hex.getResourceType() != ResourceType.FOOD || hex.getResourceCapacity() <= 0) {
            lastTurnYield = 0;
            return 0;
        }
        lastTurnYield = (int) Math.min(FOOD_PER_TURN, hex.getResourceCapacity());
        hex.decreaseResource(lastTurnYield);
        return lastTurnYield;
    }

    public int getLastTurnYield() {
        return lastTurnYield;
    }
}

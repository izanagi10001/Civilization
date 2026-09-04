package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public abstract class NavalMilitaryUnit extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    protected NavalMilitaryUnit(OwnerId ownerId, int maxActionPoints, int visionRadius, Hex startHex,
                                int foodUpkeep, MilitaryUnitKind kind) {
        super(ownerId, maxActionPoints, visionRadius, null, foodUpkeep, kind);
        if (startHex != null && (startHex.getTerrainType() != model.map.TerrainType.SEA || !placeAt(startHex))) {
            throw new IllegalArgumentException("Naval units must start on an available Sea hex");
        }
    }

    @Override
    public final UnitDomain getDomain() {
        return UnitDomain.NAVAL;
    }
}

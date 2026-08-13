package model.production;

import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.units.*;
import java.util.List;

public class UnitTask extends ProductionTask {

    private final UnitType unitType;

    public UnitTask(UnitType unitType, int totalTurns) {
        super(unitType.name(), totalTurns);
        this.unitType = unitType;
    }

    public UnitTask(UnitType unitType) {
        this(unitType, unitType.getRequiredTurns());
    }

    @Override
    public boolean onCompletion(GameState state) {
        if (state.getActiveUnits().size() >= state.getPlayerTownHall().getBaseUnitCap()) return false;
        Unit newUnit = unitType.create(state.getPlayerTownHall().getOwnerId(), null);
        Hex spawnHex = findAvailableSpawnHex(
                state.getPlayerTownHall().getCurrentHex(), state.getGameMap(), newUnit);

        if (spawnHex != null && newUnit.placeAt(spawnHex)) {
            if (state.addUnit(newUnit)) return true;
            newUnit.consume();
        }
        return false;
    }

    private Hex findAvailableSpawnHex(Hex centerHex, GameMap gameMap, Unit unit) {
        if (centerHex != null) {
            List<Hex> possibleHexes = HexUtils.getHexesInRadius(centerHex.getRow(), centerHex.getCol(), 2, gameMap.getGrid());
            for (Hex hex : possibleHexes) {
                if (hex != centerHex && hex.canAcceptUnit(unit)
                        && hex.getTerrainType() != model.map.TerrainType.MOUNTAIN) {
                    return hex;
                }
            }
        }
        return null;
    }

    public UnitType getUnitType() {
        return unitType;
    }
}

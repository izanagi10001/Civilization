package model.production;

import model.buildings.TownHall;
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

    @Override
    public void onCompletion(TownHall townHall, GameMap gameMap, List<Unit> activeUnits) {
        Hex spawnHex = findAvailableSpawnHex(townHall.getCurrentHex(), gameMap);

        if (spawnHex != null) {
            Unit newUnit = null;

            switch (unitType) {
                case WORKER:
                    newUnit = new Worker(spawnHex);
                    break;
                case BUILDER:
                    newUnit = new Builder(spawnHex);
                    break;
                case EXPLORER:
                    newUnit = new Explorer(spawnHex);
                    break;
                case BORDER_EXPANDER:
                    newUnit = new BorderExpander(spawnHex);
                    break;
            }

            if (newUnit != null) {
                activeUnits.add(newUnit);
            }
        }
    }

    private Hex findAvailableSpawnHex(Hex centerHex, GameMap gameMap) {
        if (centerHex != null && centerHex.getUnit() == null) {
            return centerHex;
        }

        if (centerHex != null) {
            List<Hex> possibleHexes = HexUtils.getHexesInRadius(centerHex.getRow(), centerHex.getCol(), 2, gameMap.getGrid());
            for (Hex hex : possibleHexes) {
                if (hex.getUnit() == null && hex.getTerrainType() != null && !hex.getTerrainType().name().equals("MOUNTAIN")) {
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
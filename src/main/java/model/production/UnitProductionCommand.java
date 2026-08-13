package model.production;

import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.units.Unit;
import model.units.UnitType;

import java.io.Serial;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class UnitProductionCommand extends AbstractProductionCommand {
    @Serial
    private static final long serialVersionUID = 1L;

    private final UnitType unitType;

    public UnitProductionCommand(UnitType unitType) {
        super(Objects.requireNonNull(unitType, "unitType").getDisplayName(),
                unitType.getRequiredTurns(), unitType.getCost());
        this.unitType = unitType;
    }

    @Override
    public ProductionCommandType getType() {
        return ProductionCommandType.UNIT;
    }

    @Override
    protected Optional<String> validateCommand(GameState state) {
        if (!state.getPlayerTownHall().isActive()) return Optional.of("Town Hall is inactive");
        if (!state.getPlayerTownHall().getLevel().meets(unitType.getRequiredTownHallLevel())) {
            return Optional.of(unitType.getRequiredTownHallLevel().getDisplayName() + " is required");
        }
        if (state.getPlayerUnits().size() >= state.getPlayerTownHall().getBaseUnitCap()) {
            return Optional.of("Unit capacity has been reached");
        }
        return Optional.empty();
    }

    @Override
    protected boolean completeCommand(GameState state) {
        if (state.getPlayerUnits().size() >= state.getPlayerTownHall().getBaseUnitCap()) return false;
        Unit unit = unitType.create(state.getPlayerId(), null);
        Hex spawnHex = findAvailableSpawnHex(state.getPlayerTownHall().getCurrentHex(), state.getGameMap(), unit);
        if (spawnHex == null || !unit.placeAt(spawnHex)) return false;
        if (state.addUnit(unit)) return true;
        unit.consume();
        return false;
    }

    private Hex findAvailableSpawnHex(Hex centerHex, GameMap gameMap, Unit unit) {
        if (centerHex == null) return null;
        List<Hex> candidates = HexUtils.getHexesInRadius(
                centerHex.getRow(), centerHex.getCol(), 2, gameMap.getGrid());
        return candidates.stream()
                .filter(hex -> hex != centerHex)
                .filter(hex -> hex.getTerrainType() != TerrainType.MOUNTAIN)
                .filter(hex -> hex.canAcceptUnit(unit))
                .findFirst()
                .orElse(null);
    }

    public UnitType getUnitType() {
        return unitType;
    }
}

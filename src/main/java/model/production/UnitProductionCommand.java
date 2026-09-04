package model.production;

import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.units.Unit;
import model.units.UnitType;
import model.units.UnitCategory;
import model.units.UnitProductionSite;
import model.buildings.Stable;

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
        if (unitType.getProductionSite() != UnitProductionSite.TOWN_HALL) {
            return Optional.of(unitType.getDisplayName() + " must be produced by a Dock");
        }
        if (!state.getPlayerTownHall().getLevel().meets(unitType.getRequiredTownHallLevel())) {
            return Optional.of(unitType.getRequiredTownHallLevel().getDisplayName() + " is required");
        }
        if (hasReachedUnitCap(state)) {
            return Optional.of("Unit capacity has been reached");
        }
        if (unitType == UnitType.CAVALRY && state.getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(Stable.class::isInstance)
                .map(Stable.class::cast)
                .noneMatch(stable -> stable.isActive() && state.isPlayerOwned(stable))) {
            return Optional.of("An active Stable is required");
        }
        return Optional.empty();
    }

    @Override
    protected boolean completeCommand(GameState state) {
        if (hasReachedUnitCap(state)) return false;
        Unit unit = unitType.create(state.getPlayerId(), null);
        Hex spawnHex = findAvailableSpawnHex(state.getPlayerTownHall().getCurrentHex(), state.getGameMap(), unit);
        if (spawnHex == null || !unit.placeAt(spawnHex)) return false;
        if (state.addUnit(unit)) {
            HexUtils.revealFogOfWar(spawnHex, unit.getVisionRadius(), state.getGameMap().getGrid());
            return true;
        }
        unit.consume();
        return false;
    }

    private Hex findAvailableSpawnHex(Hex centerHex, GameMap gameMap, Unit unit) {
        if (centerHex == null) return null;
        List<Hex> candidates = HexUtils.getHexesInRadius(
                centerHex.getRow(), centerHex.getCol(), 2, gameMap.getGrid());
        return candidates.stream()
                .filter(hex -> hex != centerHex)
                .filter(hex -> hex.getTerrainType().isBuildableLand())
                .filter(hex -> hex.canAcceptUnit(unit))
                .findFirst()
                .orElse(null);
    }

    public UnitType getUnitType() {
        return unitType;
    }

    private boolean hasReachedUnitCap(GameState state) {
        if (unitType.getCategory() == UnitCategory.MILITARY) {
            return state.getPlayerMilitaryUnits().size() >= state.getPlayerTownHall().getMilitaryUnitCap();
        }
        return state.getPlayerUnits().size() >= state.getPlayerTownHall().getBaseUnitCap();
    }
}

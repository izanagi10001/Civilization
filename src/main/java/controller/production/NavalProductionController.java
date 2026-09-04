package controller.production;

import model.buildings.Dock;
import model.game.GameState;
import model.map.Hex;
import model.resources.Treasury;
import model.units.UnitCategory;
import model.units.UnitProductionSite;
import model.units.UnitType;

import java.util.List;
import java.util.Objects;

public final class NavalProductionController {
    private final GameState state;

    public NavalProductionController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
    }

    public List<Dock> getPlayerDocks() {
        return state.getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(Dock.class::isInstance)
                .map(Dock.class::cast)
                .filter(Dock::isActive)
                .filter(state::isPlayerOwned)
                .toList();
    }

    public ProductionAvailability getAvailability(Dock dock, UnitType unitType) {
        if (dock == null || !dock.isActive() || !state.isPlayerOwned(dock)) {
            return ProductionAvailability.denied("Choose an active Dock owned by the player");
        }
        if (unitType == null || unitType.getProductionSite() != UnitProductionSite.DOCK) {
            return ProductionAvailability.denied("This unit is not produced by a Dock");
        }
        if (!state.getPlayerTownHall().getLevel().meets(unitType.getRequiredTownHallLevel())) {
            return ProductionAvailability.denied(unitType.getRequiredTownHallLevel().getDisplayName()
                    + " is required");
        }
        if (dock.getActiveProductionOrder() != null) {
            return ProductionAvailability.denied("This Dock already has an active production order");
        }
        int currentCount = unitType.getCategory() == UnitCategory.MILITARY
                ? state.getPlayerMilitaryUnits().size() : state.getPlayerUnits().size();
        int capacity = unitType.getCategory() == UnitCategory.MILITARY
                ? state.getPlayerTownHall().getMilitaryUnitCap() : state.getPlayerTownHall().getBaseUnitCap();
        if (currentCount >= capacity) return ProductionAvailability.denied("Unit capacity has been reached");
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        if (!treasury.canAfford(unitType.getCost())) {
            return ProductionAvailability.denied("The treasury cannot afford this naval unit");
        }
        return ProductionAvailability.allowed();
    }

    public boolean queue(Dock dock, UnitType unitType) {
        if (!getAvailability(dock, unitType).available()) return false;
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        if (!treasury.spend(unitType.getCost())) return false;
        if (dock.startProduction(unitType)) return true;
        treasury.refund(unitType.getCost());
        return false;
    }

    public boolean cancel(Dock dock) {
        return dock != null && dock.isActive() && state.isPlayerOwned(dock) && dock.cancelProduction();
    }
}

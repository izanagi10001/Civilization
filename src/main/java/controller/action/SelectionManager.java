package controller.action;

import model.buildings.Building;
import model.map.Hex;
import model.units.Unit;

public class SelectionManager {

    private Hex selectedHex;
    private Unit selectedUnit;
    private Building selectedBuilding;

    public void selectHex(Hex hex) {
        this.selectedHex = hex;
        if (hex != null) {
            this.selectedUnit = hex.getUnit();
            this.selectedBuilding = hex.getBuilding();
        } else {
            this.selectedUnit = null;
            this.selectedBuilding = null;
        }
    }

    public void deselect() {
        this.selectedHex = null;
        this.selectedUnit = null;
        this.selectedBuilding = null;
    }

    public Hex getSelectedHex() {
        return selectedHex;
    }

    public Unit getSelectedUnit() {
        return selectedUnit;
    }

    public Building getSelectedBuilding() {
        return selectedBuilding;
    }

    public boolean hasSelectedUnit() {
        return selectedUnit != null;
    }
}
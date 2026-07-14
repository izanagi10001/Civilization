package controller.unit;

import model.buildings.Building;
import model.map.Hex;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.units.Builder;

import java.util.Map;

public class ConstructionManager {

    public boolean constructBuilding(Builder builder, Hex targetHex, Building building, Treasury treasury, Map<ResourceType, Integer> costs, int apCost) {
        if (builder == null || targetHex == null || building == null || treasury == null) {
            return false;
        }

        if (!builder.canBuild(apCost)) {
            return false;
        }

        if (targetHex.getBuilding() != null) {
            return false;
        }

        if (!hasEnoughResources(treasury, costs)) {
            return false;
        }

        deductResources(treasury, costs);
        targetHex.setBuilding(building);
        builder.build(apCost);

        return true;
    }

    private boolean hasEnoughResources(Treasury treasury, Map<ResourceType, Integer> costs) {
        for (Map.Entry<ResourceType, Integer> cost : costs.entrySet()) {
            if (treasury.getInventory(cost.getKey()).getAmount() < cost.getValue()) {
                return false;
            }
        }
        return true;
    }

    private void deductResources(Treasury treasury, Map<ResourceType, Integer> costs) {
        for (Map.Entry<ResourceType, Integer> cost : costs.entrySet()) {
            treasury.consumeResource(cost.getKey(), cost.getValue());
        }
    }
}
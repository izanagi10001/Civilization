package view.map;

import model.buildings.BuildingType;
import model.map.Hex;
import model.resources.ResourceType;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public final class HexTileDetails {
    private HexTileDetails() {
    }

    public static List<String> describe(Hex hex) {
        if (hex == null || !hex.isDiscovered()) return List.of();
        if (hex.getTerrainType().isImpassable()) {
            return List.of("Mountain Range · BLOCKED", "No unit can enter this terrain",
                    "No resources or construction here", "Use mineable mountains for Stone and Iron");
        }
        String resource = hex.getResourceType() == null || hex.getResourceType() == ResourceType.NONE
                ? "None" : hex.getResourceType() + " · " + (int) hex.getResourceCapacity() + " remaining";
        String improvements = Arrays.stream(BuildingType.values()).filter(type -> type.isPlacementValid(hex))
                .map(BuildingType::getDisplayName).collect(Collectors.joining(", "));
        String use = hex.getBuilding() != null ? "Built: " + hex.getBuilding().getClass().getSimpleName()
                : "Suitable: " + (improvements.isEmpty() ? "No resource building" : improvements);
        String access = hex.isInsideBorder() ? "Owned · building costs and research still apply"
                : "Unclaimed · expand borders before building";
        String movement = hex.getTerrainType().isWater() ? "Requires Sailing"
                : "base " + hex.getTerrainType().getMovementCost() + " AP";
        return List.of(hex.getTerrainType().getDisplayName() + " · " + movement, "Resource: " + resource, use, access,
                "Roads, rivers and seasons affect route AP");
    }
}

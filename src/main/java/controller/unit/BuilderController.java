package controller.unit;
import model.buildings.Building;
import model.buildings.BuildingType;
import model.map.Hex;
import model.resources.Treasury;
import model.units.Builder;

public class BuilderController {
    public boolean constructBuilding(Builder builder, BuildingType type, Treasury treasury,
                                     model.technology.TechnologyManager technologies, int actionPointCost) {
        if (builder == null || type == null || treasury == null || technologies == null
                || actionPointCost <= 0 || !builder.canBuild(actionPointCost)) return false;
        Hex target = builder.getCurrentHex();
        if (target == null || !target.isInsideBorder() || target.getBuilding() != null
                || !type.canBuildOn(target, technologies) || !treasury.spend(type.getCost())) return false;
        Building building = type.create(builder.getOwnerId());
        if (!building.placeOn(target)) {
            treasury.refund(type.getCost());
            return false;
        }
        builder.build(actionPointCost);
        return true;
    }
}

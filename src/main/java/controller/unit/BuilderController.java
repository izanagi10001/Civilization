package controller.unit;
import model.buildings.Building;
import model.buildings.BuildingType;
import model.buildings.TownHallLevel;
import model.map.Hex;
import model.resources.Treasury;
import model.units.Builder;
import model.game.GameState;

public class BuilderController {
    private final GameState state;

    public BuilderController() {
        this(null);
    }

    public BuilderController(GameState state) {
        this.state = state;
    }

    public boolean constructBuilding(Builder builder, BuildingType type, Treasury treasury,
                                     model.technology.TechnologyManager technologies, int actionPointCost) {
        return constructBuilding(builder, type, treasury, technologies, TownHallLevel.BASE_CAMP, actionPointCost);
    }

    public boolean constructBuilding(Builder builder, BuildingType type, Treasury treasury,
                                     model.technology.TechnologyManager technologies,
                                     TownHallLevel townHallLevel, int actionPointCost) {
        if (builder == null || type == null || treasury == null || technologies == null
                || townHallLevel == null || actionPointCost <= 0 || !builder.canBuild(actionPointCost)) return false;
        Hex target = builder.getCurrentHex();
        if (target == null || !target.isInsideBorder() || target.getBuilding() != null
                || state != null && !state.isPlayerAllowedToUse(target)
                || !type.canBuildOn(target, technologies, townHallLevel) || !treasury.spend(type.getCost())) return false;
        Building building = type.create(builder.getOwnerId());
        if (!building.placeOn(target)) {
            treasury.refund(type.getCost());
            return false;
        }
        builder.build(actionPointCost);
        return true;
    }
}

package controller.infrastructure;

import model.buildings.Building;
import model.buildings.TownHall;
import model.buildings.TradingPost;
import model.game.GameState;
import model.infrastructure.InfrastructureType;
import model.map.Hex;
import model.map.HexEdge;
import model.map.HexUtils;
import model.map.Road;
import model.map.Wall;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.TribeCamp;
import model.units.Builder;

import java.util.List;
import java.util.Objects;

public final class InfrastructureController {
    private static final int ACTION_POINT_COST = 1;

    private final GameState state;

    public InfrastructureController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
    }

    public InfrastructureAvailability getRoadBuildAvailability(Builder builder) {
        InfrastructureAvailability builderAvailability = builderAvailability(builder, true);
        if (!builderAvailability.available()) return builderAvailability;
        Hex hex = builder.getCurrentHex();
        if (!hex.isDiscovered()) return unavailable("The road hex must be discovered.");
        if (!hex.isInsideBorder()) return unavailable("Roads can only be built inside your territory.");
        if (!hex.getTerrainType().isBuildableLand()) return unavailable("Roads cannot be built on Sea or Mountain Range.");
        if (hex.hasRoad()) return unavailable("This hex already has a road.");
        if (!state.isPlayerAllowedToUse(hex)) return unavailable("A nearby neutral tribe controls this hex.");
        if (!treasuryCanAfford(InfrastructureType.ROAD)) return unavailable("Not enough Wood and Stone for a Road.");
        return available("Build a Road for 5 Wood and 2 Stone.");
    }

    public boolean buildRoad(Builder builder) {
        if (!getRoadBuildAvailability(builder).available()) return false;
        if (!spend(InfrastructureType.ROAD)) return false;
        Road road = new Road(state.getPlayerId());
        if (!road.placeOn(builder.getCurrentHex())) {
            refund(InfrastructureType.ROAD);
            return false;
        }
        builder.build(ACTION_POINT_COST);
        state.purgeDeadUnits();
        publish(NotificationType.INFRASTRUCTURE_BUILT, "A Road was built.");
        return true;
    }

    public List<Hex> getWallBuildTargets(Builder builder) {
        if (!builderAvailability(builder, true).available() || builder.getCurrentHex() == null) return List.of();
        Hex origin = builder.getCurrentHex();
        return HexUtils.getNeighbors(origin.getRow(), origin.getCol(), state.getGameMap().getGrid()).stream()
                .filter(target -> getWallBuildAvailability(builder, target).available())
                .toList();
    }

    public InfrastructureAvailability getWallBuildAvailability(Builder builder, Hex adjacentHex) {
        InfrastructureAvailability builderAvailability = builderAvailability(builder, true);
        if (!builderAvailability.available()) return builderAvailability;
        Hex origin = builder.getCurrentHex();
        HexEdge edge = state.getGameMap().getEdge(origin, adjacentHex).orElse(null);
        if (edge == null) return unavailable("Choose a directly adjacent hex edge.");
        if (!origin.isDiscovered() || !adjacentHex.isDiscovered()) {
            return unavailable("Both sides of a Wall must be discovered.");
        }
        if (!origin.isInsideBorder() && !adjacentHex.isInsideBorder()) {
            return unavailable("At least one side of a Wall must be inside your territory.");
        }
        if (!origin.getTerrainType().isBuildableLand() || !adjacentHex.getTerrainType().isBuildableLand()) {
            return unavailable("Walls cannot border Sea or Mountain Range.");
        }
        if (edge.getWall().isPresent()) return unavailable("This edge already contains a Wall.");
        if (!treasuryCanAfford(InfrastructureType.WALL)) return unavailable("Not enough Wood and Stone for a Wall.");
        return available("Build a Wall for 5 Wood and 15 Stone.");
    }

    public boolean buildWall(Builder builder, Hex adjacentHex) {
        if (!getWallBuildAvailability(builder, adjacentHex).available()) return false;
        if (!spend(InfrastructureType.WALL)) return false;
        Hex protectedHex = builder.getCurrentHex().isInsideBorder() ? builder.getCurrentHex() : adjacentHex;
        Wall wall = new Wall(state.getPlayerId());
        HexEdge edge = state.getGameMap().getEdge(builder.getCurrentHex(), adjacentHex).orElseThrow();
        if (!edge.placeWall(wall, protectedHex)) {
            refund(InfrastructureType.WALL);
            return false;
        }
        builder.build(ACTION_POINT_COST);
        state.purgeDeadUnits();
        publish(NotificationType.INFRASTRUCTURE_BUILT, "A defensive Wall was built.");
        return true;
    }

    public InfrastructureAvailability getBuildingDemolitionAvailability(Builder builder, Building building) {
        InfrastructureAvailability builderAvailability = builderAvailability(builder, false);
        if (!builderAvailability.available()) return builderAvailability;
        if (building == null || !building.isActive() || building.getCurrentHex() == null) {
            return unavailable("There is no active building to demolish.");
        }
        if (building instanceof TownHall || building instanceof TradingPost || building instanceof TribeCamp) {
            return unavailable("This structure cannot be demolished voluntarily.");
        }
        if (!state.isPlayerOwned(building)) return unavailable("Only your own buildings can be demolished.");
        if (HexUtils.distance(state.getGameMap(), builder.getCurrentHex(), building.getCurrentHex()) > 1) {
            return unavailable("The Builder must stand on or beside the building.");
        }
        return available("Demolition costs 1 Action Point and refunds no resources.");
    }

    public boolean demolishBuilding(Builder builder, Building building) {
        if (!getBuildingDemolitionAvailability(builder, building).available()) return false;
        building.destroy();
        builder.decreaseActionPoints(ACTION_POINT_COST);
        publish(NotificationType.INFRASTRUCTURE_DEMOLISHED, "A building was demolished.");
        return true;
    }

    public InfrastructureAvailability getRoadDemolitionAvailability(Builder builder) {
        InfrastructureAvailability builderAvailability = builderAvailability(builder, false);
        if (!builderAvailability.available()) return builderAvailability;
        Road road = builder.getCurrentHex() == null ? null : builder.getCurrentHex().getRoad().orElse(null);
        if (road == null || !road.isActive()) return unavailable("This hex has no active Road.");
        if (!road.isOwnedBy(state.getPlayerId())) return unavailable("Only your own Road can be demolished.");
        return available("Road demolition costs 1 Action Point and refunds no resources.");
    }

    public boolean demolishRoad(Builder builder) {
        if (!getRoadDemolitionAvailability(builder).available()) return false;
        builder.getCurrentHex().getRoad().orElseThrow().destroy();
        builder.decreaseActionPoints(ACTION_POINT_COST);
        publish(NotificationType.INFRASTRUCTURE_DEMOLISHED, "A Road was demolished.");
        return true;
    }

    public List<Wall> getWallDemolitionTargets(Builder builder) {
        if (!builderAvailability(builder, false).available() || builder.getCurrentHex() == null) return List.of();
        return state.getGameMap().getEdges().stream()
                .filter(edge -> edge.contains(builder.getCurrentHex()))
                .map(edge -> edge.getWall().orElse(null))
                .filter(Objects::nonNull)
                .filter(Wall::isActive)
                .filter(wall -> wall.isOwnedBy(state.getPlayerId()))
                .toList();
    }

    public boolean demolishWall(Builder builder, Wall wall) {
        if (builder == null || wall == null || !getWallDemolitionTargets(builder).contains(wall)) return false;
        wall.destroy();
        builder.decreaseActionPoints(ACTION_POINT_COST);
        publish(NotificationType.INFRASTRUCTURE_DEMOLISHED, "A Wall was demolished.");
        return true;
    }

    private InfrastructureAvailability builderAvailability(Builder builder, boolean requiresCharge) {
        if (builder == null || !builder.isAlive() || !state.isPlayerOwned(builder) || builder.getCurrentHex() == null) {
            return unavailable("A living player-owned Builder is required.");
        }
        if (builder.getActionPoints() < ACTION_POINT_COST) return unavailable("The Builder needs 1 Action Point.");
        if (requiresCharge && builder.getCharges() <= 0) return unavailable("The Builder has no construction charges.");
        return available("The Builder is ready.");
    }

    private boolean treasuryCanAfford(InfrastructureType type) {
        return state.getPlayerTownHall().getTreasury().canAfford(type.getCost());
    }

    private boolean spend(InfrastructureType type) {
        return state.getPlayerTownHall().getTreasury().spend(type.getCost());
    }

    private void refund(InfrastructureType type) {
        state.getPlayerTownHall().getTreasury().refund(type.getCost());
    }

    private void publish(NotificationType type, String message) {
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(), type, message));
    }

    private InfrastructureAvailability available(String message) {
        return InfrastructureAvailability.available(message);
    }

    private InfrastructureAvailability unavailable(String message) {
        return InfrastructureAvailability.unavailable(message);
    }
}

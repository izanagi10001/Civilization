package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.buildings.Building;
import model.buildings.Dock;
import model.buildings.ResourceBuilding;
import model.game.GameState;
import model.map.Hex;
import model.resources.ResourceType;
import model.economy.TurnResourceLedger;
import model.buildings.TownHall;
import model.technology.TechnologyManager;
import model.tribe.TribeType;
import model.infrastructure.AdjacencyBonusCalculator;
import model.buildings.Farm;
import model.buildings.Stable;
import model.buildings.MultiResourceProducer;
import model.climate.Season;

public final class BuildingEconomySystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        TurnResourceLedger treasury = context.resources();
        TechnologyManager technologies = context.state().getPlayerTownHall().getTechnologyManager();
        processBuilding(context.state().getPlayerTownHall(), treasury, technologies,
                context.state(), context.endingTurn());
        for (Hex hex : context.state().getGameMap().getAllHexes()) {
            Building building = hex == null ? null : hex.getBuilding();
            if (context.state().isPlayerOwned(building) && building != context.state().getPlayerTownHall()) {
                processBuilding(building, treasury, technologies, context.state(), context.endingTurn());
            }
        }
        new AdjacencyBonusCalculator().calculate(context.state().getGameMap(), context.state().getPlayerId())
                .forEach(treasury::credit);
    }

    private void processBuilding(Building building, TurnResourceLedger treasury, TechnologyManager technologies,
                                 GameState state, int endingTurn) {
        if (building == null || !building.isOperationalAt(endingTurn)) return;
        if (building.getUpkeepCost() > 0
                && !treasury.spend(building.getUpkeepResourceType(), building.getUpkeepCost())) {
            building.handleMissedUpkeep();
            return;
        }
        building.resetMissedUpkeep();
        if (building instanceof MultiResourceProducer producer) {
            producer.getBaseProduction().forEach((resourceType, amount) -> {
                int adjustedAmount = building instanceof TownHall ? amount
                        : state.getHappiness().getStatus().adjustProduction(amount);
                if (adjustedAmount > 0) treasury.credit(resourceType, adjustedAmount);
            });
            return;
        }
        int produced = applySeasonModifier(building, produceResources(building, technologies, state),
                state.getClimateState().getSeason());
        produced = applyAllianceBonus(building, produced, state);
        produced = state.getHappiness().getStatus().adjustProduction(produced);
        if (produced > 0 && building.getProducedResourceType() != null) {
            treasury.credit(building.getProducedResourceType(), produced);
        }
    }

    private int applySeasonModifier(Building building, int produced, Season season) {
        if (produced <= 0) return 0;
        if (season == Season.SPRING && (building instanceof Farm || building instanceof Stable)) {
            return produced + 1;
        }
        if (season == Season.WINTER && building instanceof Farm) return Math.max(0, produced - 1);
        return produced;
    }

    private int applyAllianceBonus(Building building, int produced, GameState state) {
        if (produced <= 0) return produced;
        if (building.getProducedResourceType() == ResourceType.FOOD
                && state.hasActiveAlliance(TribeType.FARMER)) {
            produced += Math.max(1, (int) Math.floor(produced * 0.1));
        }
        if (building instanceof ResourceBuilding resourceBuilding && isMine(resourceBuilding)
                && state.hasActiveAlliance(TribeType.MOUNTAIN)) {
            produced += Math.max(1, (int) Math.floor(produced * 0.1));
        }
        if (building instanceof Dock && state.hasActiveAlliance(TribeType.COASTAL)) {
            produced++;
        }
        return produced;
    }

    private int produceResources(Building building, TechnologyManager technologies, GameState state) {
        if (building instanceof Dock dock) return dock.produceResources(state.getGameMap());
        if (building instanceof ResourceBuilding resourceBuilding && isMine(resourceBuilding)) {
            return resourceBuilding.produceResources(technologies.getMineEfficiencyMultiplier());
        }
        return building.produceResources();
    }

    private boolean isMine(ResourceBuilding building) {
        return building.getProducedResourceType() == ResourceType.STONE
                || building.getProducedResourceType() == ResourceType.IRON;
    }
}

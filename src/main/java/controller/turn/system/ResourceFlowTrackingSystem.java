package controller.turn.system;

import controller.turn.TurnContext;
import model.economy.ResourceFlowReport;
import model.resources.ResourceType;
import model.resources.Treasury;

import java.util.EnumMap;
import java.util.Map;
import java.util.List;

public final class ResourceFlowTrackingSystem {
    private static final List<ResourceType> TRACKED_RESOURCES = List.of(
            ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON);
    private final Map<ResourceType, Integer> baseline = new EnumMap<>(ResourceType.class);
    private int trackedTurn;

    public void captureBaseline(TurnContext context) {
        baseline.clear();
        Treasury treasury = context.state().getPlayerTownHall().getTreasury();
        for (ResourceType type : TRACKED_RESOURCES) baseline.put(type, treasury.getAmount(type));
        trackedTurn = context.endingTurn();
    }

    public void publishReport(TurnContext context) {
        if (trackedTurn != context.endingTurn() || baseline.size() != TRACKED_RESOURCES.size()) return;
        Treasury treasury = context.state().getPlayerTownHall().getTreasury();
        EnumMap<ResourceType, Integer> changes = new EnumMap<>(ResourceType.class);
        for (ResourceType type : TRACKED_RESOURCES) {
            changes.put(type, treasury.getAmount(type) - baseline.get(type));
        }
        context.state().setResourceFlowReport(new ResourceFlowReport(context.endingTurn(), changes));
    }
}

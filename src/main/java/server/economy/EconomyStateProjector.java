package server.economy;

import model.buildings.Building;
import model.buildings.BuildingType;
import model.production.ProductionCommand;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.UnitProductionSite;
import model.units.UnitType;
import model.units.Worker;
import server.game.AuthoritativeMatchState;
import server.game.MatchActions;
import server.game.MatchPlayer;
import server.validation.ActionRejection;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public final class EconomyStateProjector {
    private final ServerConstructionService construction = new ServerConstructionService();

    public void project(Map<String, String> fields, AuthoritativeMatchState match, MatchPlayer player) {
        int index = 0;
        var owner = player.playerId();
        var townHall = player.gameState().getPlayerTownHall();
        for (var unit : player.gameState().getPlayerUnits()) {
            if (unit instanceof Builder) {
                for (BuildingType type : BuildingType.values()) {
                    add(fields, index++, MatchActions.BUILD_BUILDING, unit.getId().toString(), type.name(),
                            type.getDisplayName(), type.getCost(),
                            construction.constructionFailure(match, owner, unit.getId().toString(), type));
                }
            }
            if (unit instanceof Worker && unit.getCurrentHex() != null) {
                Building building = unit.getCurrentHex().getBuilding();
                if (building != null && building.isOwnedBy(owner) && building.getWorkerCapacity() > 0) {
                    add(fields, index++, MatchActions.STATION_WORKER, unit.getId().toString(),
                            building.getId().toString(), "Station worker at " + building.getClass().getSimpleName(),
                            Map.of(), construction.workerFailure(match, owner, unit.getId().toString(),
                                    building.getId().toString()));
                }
            }
        }
        for (UnitType type : UnitType.values()) {
            if (type.getProductionSite() != UnitProductionSite.TOWN_HALL) continue;
            add(fields, index++, MatchActions.QUEUE_UNIT, "", type.name(),
                    type.getDisplayName() + " (" + type.getRequiredTurns() + " turns)", type.getCost(),
                    MatchEconomyActionFactory.productionFailure(match, owner, MatchActions.QUEUE_UNIT, type.name()));
        }
        for (TechnologyType type : TechnologyType.values()) {
            add(fields, index++, MatchActions.QUEUE_TECHNOLOGY, "", type.name(),
                    type.getDisplayName() + " (" + type.getRequiredTurns() + " turns)", type.getCost(),
                    MatchEconomyActionFactory.productionFailure(match, owner, MatchActions.QUEUE_TECHNOLOGY, type.name()));
        }
        if (townHall.getLevel().next().isPresent()) {
            var level = townHall.getLevel().next().orElseThrow();
            add(fields, index++, MatchActions.QUEUE_TOWN_HALL_UPGRADE, "", "",
                    "Upgrade to " + level.getDisplayName() + " (" + level.getRequiredTurns() + " turns)",
                    level.getUpgradeCost(), MatchEconomyActionFactory.productionFailure(
                            match, owner, MatchActions.QUEUE_TOWN_HALL_UPGRADE, ""));
        }
        fields.put("local.economy.options.count", String.valueOf(index));
        fields.put("local.economy.summary", townHall.getLevel().getDisplayName() + " | Production: "
                + townHall.getProductionQueue().getActiveProductionCommand().map(this::summary).orElse("Idle")
                + " | Research: "
                + townHall.getProductionQueue().getActiveResearchCommand().map(this::summary).orElse("Idle"));
    }

    private String summary(ProductionCommand command) {
        return command.getName() + " — " + command.getTurnsRemaining() + '/' + command.getTotalTurns() + " turns left";
    }

    private void add(Map<String, String> fields, int index, String action, String subject, String target,
                     String label, Map<ResourceType, Integer> cost, Optional<ActionRejection> failure) {
        String prefix = "local.economy.options." + index + '.';
        fields.put(prefix + "action", action);
        fields.put(prefix + "subjectId", subject);
        fields.put(prefix + "target", target);
        fields.put(prefix + "label", label);
        fields.put(prefix + "enabled", String.valueOf(failure.isEmpty()));
        fields.put(prefix + "reason", failure.map(ActionRejection::message).orElse(""));
        fields.put(prefix + "cost", cost.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getValue() + " " + entry.getKey()).collect(Collectors.joining(", ")));
    }
}

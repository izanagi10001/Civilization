package server.visibility;

import model.buildings.Apothecary;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Builder;
import protocol.state.MatchStateFields;
import server.game.AuthoritativeMatchState;
import server.game.MatchPlayer;
import server.item.ServerApothecaryService;
import server.validation.ActionRejection;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public final class ApothecaryStateProjector {
    private final ServerApothecaryService service = new ServerApothecaryService();

    public void project(Map<String, String> state, AuthoritativeMatchState match, MatchPlayer viewer) {
        state.put(MatchStateFields.TOWN_HALL_LEVEL,
                String.valueOf(viewer.gameState().getPlayerTownHall().getLevel().getNumber()));
        state.put(MatchStateFields.INVENTORY_ID, viewer.itemInventory().getId().toString());
        state.put(MatchStateFields.INVENTORY_CREATED_AT, viewer.itemInventory().getCreatedAt().toString());
        List<ConsumableItem> items = viewer.itemInventory().items();
        state.put(MatchStateFields.ITEM_COUNT, String.valueOf(items.size()));
        for (int index = 0; index < items.size(); index++) {
            ConsumableItem item = items.get(index);
            state.put(MatchStateFields.item(index, "id"), item.getId().toString());
            state.put(MatchStateFields.item(index, "createdAt"), item.getCreatedAt().toString());
            state.put(MatchStateFields.item(index, "type"), item.getType().name());
        }
        List<Apothecary> apothecaries = match.gameMap().getAllHexes().stream()
                .map(Hex::getBuilding).filter(Apothecary.class::isInstance).map(Apothecary.class::cast)
                .filter(building -> building.isActive() && building.isOwnedBy(viewer.playerId()))
                .sorted(Comparator.comparing(building -> building.getId().toString())).toList();
        state.put(MatchStateFields.APOTHECARY_COUNT, String.valueOf(apothecaries.size()));
        for (int index = 0; index < apothecaries.size(); index++) {
            int fieldIndex = index;
            Apothecary building = apothecaries.get(index);
            state.put(MatchStateFields.apothecary(index, "id"), building.getId().toString());
            state.put(MatchStateFields.apothecary(index, "row"), String.valueOf(building.getCurrentHex().getRow()));
            state.put(MatchStateFields.apothecary(index, "column"), String.valueOf(building.getCurrentHex().getCol()));
            state.put(MatchStateFields.apothecary(index, "operational"),
                    String.valueOf(building.isOperationalAt(viewer.gameState().getCurrentTurn())));
            building.getProductionQueue().activeOrder().ifPresent(order -> {
                state.put(MatchStateFields.apothecary(fieldIndex, "orderId"), order.getId().toString());
                state.put(MatchStateFields.apothecary(fieldIndex, "orderCreatedAt"), order.getCreatedAt().toString());
                state.put(MatchStateFields.apothecary(fieldIndex, "queuedType"), order.getItemType().name());
                state.put(MatchStateFields.apothecary(fieldIndex, "turnsRemaining"),
                        String.valueOf(order.getTurnsRemaining()));
            });
        }
        putOptions(state, match, viewer, apothecaries);
    }

    private void putOptions(Map<String, String> state, AuthoritativeMatchState match, MatchPlayer viewer,
                            List<Apothecary> apothecaries) {
        int index = 0;
        List<Builder> builders = viewer.gameState().getActiveUnits().stream()
                .filter(Builder.class::isInstance).map(Builder.class::cast)
                .filter(builder -> builder.isAlive() && builder.isOwnedBy(viewer.playerId())
                        && builder.getCurrentHex() != null)
                .sorted(Comparator.comparing(builder -> builder.getId().toString())).toList();
        for (Builder builder : builders) {
            putOption(state, index++, "BUILD_APOTHECARY", builder.getId().toString(), "",
                    "Builder at " + location(builder.getCurrentHex()) + " • " + builder.getCharges() + " charges",
                    service.constructionFailure(match, viewer.playerId(), builder.getId().toString()),
                    cost(Apothecary.CONSTRUCTION_COST) + " • 1 AP + 1 charge • Plains • Town Hall 2");
        }
        for (Apothecary building : apothecaries) {
            for (ConsumableItemType type : ConsumableItemType.values()) {
                putOption(state, index++, "QUEUE_ITEM", building.getId().toString(), type.name(),
                        type.getDisplayName() + " at " + location(building.getCurrentHex()),
                        service.productionFailure(match, viewer.playerId(), building.getId().toString(), type),
                        cost(type.getCost()) + " • 1 owner turn");
            }
        }
        state.put(MatchStateFields.APOTHECARY_OPTIONS + ".count", String.valueOf(index));
    }

    private static void putOption(Map<String, String> state, int index, String action, String subject,
                                  String target, String label, Optional<ActionRejection> failure,
                                  String cost) {
        String prefix = MatchStateFields.APOTHECARY_OPTIONS;
        state.put(MatchStateFields.actionOption(prefix, index, "action"), action);
        state.put(MatchStateFields.actionOption(prefix, index, "subjectId"), subject);
        state.put(MatchStateFields.actionOption(prefix, index, "target"), target);
        state.put(MatchStateFields.actionOption(prefix, index, "label"), label);
        state.put(MatchStateFields.actionOption(prefix, index, "enabled"), String.valueOf(failure.isEmpty()));
        state.put(MatchStateFields.actionOption(prefix, index, "reason"), failure.map(ActionRejection::message).orElse(""));
        state.put(MatchStateFields.actionOption(prefix, index, "cost"), cost);
    }

    private static String location(Hex hex) {
        return "(" + hex.getRow() + ", " + hex.getCol() + ")";
    }

    private static String cost(Map<ResourceType, Integer> resources) {
        return resources.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getValue() + " " + entry.getKey().name())
                .collect(Collectors.joining(" + "));
    }
}

package model.combat;

import model.buildings.Outpost;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.tribe.Tribe;

import java.util.Map;

public final class TribeDefeatService {
    public void defeat(GameState state, Tribe tribe) {
        if (state == null || tribe == null || tribe.isDefeated()) return;
        tribe.markDefeated();
        state.getUnitsOwnedBy(tribe.getOwnerId()).forEach(state::removeUnit);
        for (Hex hex : HexUtils.getHexesInRadius(tribe.getCampHex().getRow(), tribe.getCampHex().getCol(),
                1, state.getGameMap().getGrid())) {
            if (hex.getTerrainType() != model.map.TerrainType.MOUNTAIN) hex.setInsideBorder(true);
        }
        if (tribe.getCampHex().getBuilding() == null) {
            new Outpost(state.getPlayerId()).placeOn(tribe.getCampHex());
        }
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        lootFor(tribe).forEach(treasury::addResource);
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.TRIBE_DEFEATED, tribe.getName() + " was defeated and became an Outpost."));
    }

    private Map<ResourceType, Integer> lootFor(Tribe tribe) {
        return switch (tribe.getType()) {
            case FARMER -> Map.of(ResourceType.FOOD, 25);
            case WARRIOR -> Map.of(ResourceType.IRON, 15);
            case TRADER -> Map.of(ResourceType.WOOD, 10, ResourceType.STONE, 10);
            case MOUNTAIN -> Map.of(ResourceType.STONE, 15, ResourceType.IRON, 5);
            case COASTAL -> Map.of(ResourceType.FOOD, 15, ResourceType.WOOD, 5);
        };
    }
}

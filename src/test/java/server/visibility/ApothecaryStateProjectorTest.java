package server.visibility;

import client.match.MatchStateParser;
import client.state.ClientState;
import model.buildings.Apothecary;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import protocol.state.MatchStateFields;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;
import server.game.AuthoritativeMatchState;
import server.game.MatchPlayer;
import server.game.MatchTestAccess;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApothecaryStateProjectorTest {
    private static final Instant NOW = Instant.parse("2026-09-06T14:00:00Z");

    @Test
    void alliedVisibleApothecaryNeverRevealsItsQueueInventoryOrAvailableActions() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer owner = match.players().get(0);
        MatchPlayer ally = match.players().get(1);
        Apothecary building = place(match, owner);
        owner.gameState().getPlayerTownHall().getTreasury().addResource(ResourceType.IRON, 20);
        assertTrue(building.queueItem(ConsumableItemType.COMBAT,
                owner.gameState().getPlayerTownHall().getTreasury(), NOW));
        ConsumableItem item = ConsumableItem.create(ConsumableItemType.TELEPORT, NOW);
        owner.itemInventory().add(item);
        AllianceRequest alliance = new AllianceRequest(AllianceRequestId.create(), NOW,
                owner.playerId(), ally.playerId());
        match.requestAlliance(alliance);
        assertTrue(match.acceptAlliance(alliance.id(), ally.playerId()));
        match.refreshExploration();

        Map<String, String> ownerState = project(match, owner);
        Map<String, String> allyState = project(match, ally);

        assertEquals("1", ownerState.get(MatchStateFields.ITEM_COUNT));
        assertEquals(item.getId().toString(), ownerState.get(MatchStateFields.item(0, "id")));
        assertEquals("COMBAT", ownerState.get(MatchStateFields.apothecary(0, "queuedType")));
        assertEquals("0", allyState.get(MatchStateFields.ITEM_COUNT));
        assertEquals("0", allyState.get(MatchStateFields.APOTHECARY_COUNT));
        assertTrue(allyState.entrySet().stream().anyMatch(entry ->
                entry.getKey().startsWith("buildings.") && entry.getValue().equals(building.getId().toString())));
        assertFalse(allyState.containsValue(item.getId().toString()));
        assertFalse(allyState.containsValue(building.getProductionQueue().activeOrder().orElseThrow().getId().toString()));
        assertFalse(allyState.containsValue(owner.itemInventory().getId().toString()));
        assertFalse(allyState.entrySet().stream().anyMatch(entry ->
                entry.getKey().startsWith("local.apothecary.options.")
                        && entry.getValue().equals(building.getId().toString())));
    }

    @Test
    void parserCopiesPrivateItemsQueueIdentitiesAndServerAvailabilityImmutably() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer owner = match.players().get(0);
        Apothecary building = place(match, owner);
        assertTrue(building.queueItem(ConsumableItemType.MOVEMENT,
                owner.gameState().getPlayerTownHall().getTreasury(), NOW));
        ConsumableItem item = ConsumableItem.create(ConsumableItemType.COMBAT, NOW);
        owner.itemInventory().add(item);
        var view = new MatchStateParser().parse(new ClientState(match.revision(), "STATE_REFRESHED", project(match, owner)));
        var production = view.production();

        assertEquals(owner.itemInventory().getId().toString(), production.inventoryId());
        assertEquals(item.getCreatedAt(), production.items().get(0).createdAt());
        assertEquals("COMBAT", production.items().get(0).type());
        assertEquals(building.getProductionQueue().activeOrder().orElseThrow().getId().toString(),
                production.apothecaries().get(0).orderId());
        assertEquals(1, production.apothecaries().get(0).turnsRemaining());
        assertEquals(NOW, production.apothecaries().get(0).orderCreatedAt().orElseThrow());
        assertTrue(production.apothecaryOptions().stream().filter(option -> option.action().equals("QUEUE_ITEM"))
                .allMatch(option -> !option.enabled() && option.reason().contains("active order")));
        assertThrows(UnsupportedOperationException.class, () -> production.items().clear());
        assertThrows(UnsupportedOperationException.class, () -> production.apothecaries().clear());
        assertThrows(UnsupportedOperationException.class, () -> production.apothecaryOptions().clear());
        owner.itemInventory().remove(item.getId());
        assertEquals(1, production.items().size());
    }

    private static Map<String, String> project(AuthoritativeMatchState match, MatchPlayer viewer) {
        return new MatchStateProjector().project(match, viewer.playerId(), match.revision(), "STATE_REFRESHED")
                .visibleState();
    }

    private static Apothecary place(AuthoritativeMatchState match, MatchPlayer owner) {
        var hex = match.gameMap().getAllHexes().stream().filter(candidate -> candidate.getBuilding() == null
                && match.territoryOwner(new model.climate.MapPosition(candidate.getRow(), candidate.getCol()))
                .filter(owner.playerId()::equals).isPresent()).findFirst().orElseThrow();
        Apothecary building = new Apothecary(owner.playerId());
        assertTrue(building.placeOn(hex));
        return building;
    }
}

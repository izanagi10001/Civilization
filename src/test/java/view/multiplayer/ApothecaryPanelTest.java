package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchStateParser;
import client.match.MatchViewState;
import client.network.SendReceipt;
import client.network.SendStatus;
import client.state.ClientState;
import model.buildings.Apothecary;
import model.buildings.TownHallLevel;
import model.climate.MapPosition;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.map.TerrainType;
import model.units.Builder;
import org.junit.jupiter.api.Test;
import protocol.message.MessageId;
import server.game.AuthoritativeMatchState;
import server.game.MatchTestAccess;
import server.item.ServerApothecaryService;
import server.visibility.MatchStateProjector;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApothecaryPanelTest {
    @Test
    void buildProductionAndItemControlsFollowAuthoritativeAvailability() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        var owner = match.players().get(0);
        Builder builder = owner.gameState().getPlayerUnits().stream().filter(Builder.class::isInstance)
                .map(Builder.class::cast).findFirst().orElseThrow();
        var hex = match.gameMap().getAllHexes().stream().filter(candidate -> candidate.getBuilding() == null
                && candidate.getTerrainType() == TerrainType.PLAINS && candidate.getUnits().isEmpty()
                && match.territoryOwner(new MapPosition(candidate.getRow(), candidate.getCol()))
                .filter(owner.playerId()::equals).isPresent()).findFirst().orElseThrow();
        assertTrue(builder.relocateByHazard(hex));
        RecordingActions actions = new RecordingActions();
        AtomicReference<ApothecaryPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            panel.set(new ApothecaryPanel(actions, receipt -> { }));
            panel.get().render(view(match));
            assertFalse(panel.get().isBuildEnabled());
            assertFalse(panel.get().isUseEnabled());
        });
        assertTrue(owner.gameState().getPlayerTownHall().upgradeTo(TownHallLevel.SETTLEMENT));
        SwingUtilities.invokeAndWait(() -> {
            panel.get().render(view(match));
            panel.get().selectBuilder(builder.getId().toString());
            assertTrue(panel.get().isBuildEnabled(), panel.get().displayedBuildReason());
            panel.get().clickBuild();
            assertEquals("build:" + builder.getId(), actions.lastAction.get());
        });
        Apothecary building = new ServerApothecaryService().construct(match, owner.playerId(), builder.getId().toString());
        owner.itemInventory().add(ConsumableItem.create(ConsumableItemType.MOVEMENT, Instant.now()));
        SwingUtilities.invokeAndWait(() -> {
            panel.get().render(view(match));
            panel.get().selectItem(building.getId().toString(), "MOVEMENT");
            assertTrue(panel.get().isQueueEnabled());
            assertTrue(panel.get().displayedInventory().contains("MOVEMENT × 1"));
            assertTrue(panel.get().isUseEnabled());
            panel.get().selectUseItem(owner.itemInventory().items().get(0).getId().toString());
            panel.get().selectUseUnit(builder.getId().toString());
            panel.get().clickUse();
            assertTrue(actions.lastAction.get().startsWith("use:"));
            panel.get().clickQueue();
            assertEquals("queue:" + building.getId() + ":MOVEMENT", actions.lastAction.get());
        });
        new ServerApothecaryService().queue(match, owner.playerId(), building.getId().toString(),
                ConsumableItemType.MOVEMENT, Instant.now());
        SwingUtilities.invokeAndWait(() -> {
            panel.get().render(view(match));
            assertFalse(panel.get().isQueueEnabled());
        });
        match.endTurn(owner.playerId());
        SwingUtilities.invokeAndWait(() -> {
            panel.get().render(view(match));
            assertFalse(panel.get().isBuildEnabled());
            assertFalse(panel.get().isQueueEnabled());
            assertFalse(panel.get().isUseEnabled());
        });
    }

    @Test
    void economyUpgradeAndResearchSendExplicitServerActionsAndWaitForTheActiveTurn() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        match.players().get(0).gameState().getPlayerTownHall().getTreasury()
                .addResource(model.resources.ResourceType.STONE, 30);
        RecordingActions actions = new RecordingActions();
        AtomicReference<EconomyPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            panel.set(new EconomyPanel(actions, receipt -> { }));
            panel.get().render(view(match));
            assertTrue(panel.get().isActionEnabled("QUEUE_TOWN_HALL_UPGRADE"));
            panel.get().clickAction("QUEUE_TOWN_HALL_UPGRADE");
            assertEquals("upgrade", actions.lastAction.get());
        });
        match.endTurn(match.players().get(0).playerId());
        SwingUtilities.invokeAndWait(() -> {
            panel.get().render(view(match));
            assertFalse(panel.get().isActionEnabled("QUEUE_TOWN_HALL_UPGRADE"));
            assertFalse(panel.get().isActionEnabled("QUEUE_UNIT"));
            assertFalse(panel.get().isActionEnabled("QUEUE_TECHNOLOGY"));
        });
    }

    private static MatchViewState view(AuthoritativeMatchState match) {
        return new MatchStateParser().parse(ClientState.from(new MatchStateProjector().project(
                match, match.players().get(0).playerId(), match.revision(), "STATE_REFRESHED")));
    }

    private static final class RecordingActions implements MatchUiActions {
        private final AtomicReference<String> lastAction = new AtomicReference<>();
        @Override public SendReceipt moveUnit(String unitId, int row, int column) { return accepted(); }
        @Override public SendReceipt endTurn() { return accepted(); }
        @Override public SendReceipt refreshState() { return accepted(); }
        @Override public SendReceipt buildApothecary(String builderId) {
            lastAction.set("build:" + builderId);
            return accepted();
        }
        @Override public SendReceipt queueItem(String buildingId, String type) {
            lastAction.set("queue:" + buildingId + ':' + type);
            return accepted();
        }
        @Override public SendReceipt useItem(String itemId, String unitId, int row, int column) {
            lastAction.set("use:" + itemId + ':' + unitId + ':' + row + ':' + column);
            return accepted();
        }
        @Override public SendReceipt queueTownHallUpgrade() {
            lastAction.set("upgrade");
            return accepted();
        }
        private static SendReceipt accepted() {
            return new SendReceipt(MessageId.create(), SendStatus.QUEUED, 1, "");
        }
    }
}

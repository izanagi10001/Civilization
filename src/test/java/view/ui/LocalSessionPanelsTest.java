package view.ui;

import controller.session.LocalGameSession;
import controller.session.LocalGameSessionFactory;
import controller.GameInitializer;
import model.buildings.Dock;
import model.buildings.TownHallLevel;
import model.game.GameState;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.scenario.EvaluationScenario;
import model.units.Builder;
import model.units.UnitType;
import org.junit.jupiter.api.Test;
import util.save.SaveOperationResult;

import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.stream.Stream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalSessionPanelsTest {
    @Test
    void unitPanelRendersSessionHealthAndHidesAnEmptySelection() throws Exception {
        LocalGameSession session = scenario();
        Builder builder = session.state().getPlayerUnits().stream().filter(Builder.class::isInstance)
                .map(Builder.class::cast).findFirst().orElseThrow();
        long randomState = session.state().getRandomSource().getState();
        int currentTurn = session.state().getCurrentTurn();

        SwingUtilities.invokeAndWait(() -> {
            UnitActionPanel panel = new UnitActionPanel(session);
            panel.updatePanel(builder.getCurrentHex(), builder, ignored -> {}, ignored -> {});

            JProgressBar health = children(panel).filter(JProgressBar.class::isInstance)
                    .map(JProgressBar.class::cast).findFirst().orElseThrow();
            assertEquals(builder.getHitPoints(), health.getValue());
            assertEquals(builder.getMaxHitPoints(), health.getMaximum());
            assertTrue(panel.isVisible());
            assertTrue(children(panel).anyMatch(CustomButton.class::isInstance));
            panel.updatePanel(null, null, null, null);
            assertFalse(panel.isVisible());
        });

        assertEquals(randomState, session.state().getRandomSource().getState());
        assertEquals(currentTurn, session.state().getCurrentTurn());
    }

    @Test
    void productionPanelUsesTheSameQueueAsItsSession() throws Exception {
        LocalGameSession session = scenario();
        session.production().cancelActiveCommand();

        SwingUtilities.invokeAndWait(() -> {
            SlidingMenuPanel panel = new SlidingMenuPanel(session, 1280, 800, 330, () -> {});
            assertTrue(children(panel).filter(CustomButton.class::isInstance).count() > 1);

            assertTrue(session.production().queueUnit(UnitType.WORKER));
            panel.refreshProductionList();

            assertTrue(children(panel).filter(CustomButton.class::isInstance).count() > 1);
            assertTrue(session.state().getPlayerTownHall().getProductionQueue().getActiveCommand().isPresent());
        });
    }

    @Test
    void productionPanelExposesDockQueuesWithoutDuplicatingThemInTownProduction() throws Exception {
        GameState state = new GameInitializer().setupNewGame(8_114L);
        assertTrue(state.getPlayerTownHall().upgradeTo(TownHallLevel.SETTLEMENT));
        Hex coast = state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.COAST)
                .filter(hex -> hex.getBuilding() == null).findFirst().orElseThrow();
        assertTrue(new Dock(state.getPlayerId()).placeOn(coast));
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 100);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.IRON, 20);
        LocalGameSession session = new LocalGameSessionFactory((slot, game) -> SaveOperationResult.success(null))
                .resume(state);

        SwingUtilities.invokeAndWait(() -> {
            SlidingMenuPanel panel = new SlidingMenuPanel(session, 1280, 800, 330, () -> {});
            List<String> buttons = children(panel).filter(CustomButton.class::isInstance)
                    .map(CustomButton.class::cast).map(CustomButton::getText).toList();
            assertEquals(1, buttons.stream().filter(text -> text.startsWith("Fishing Boat")).count());
            assertEquals(1, buttons.stream().filter(text -> text.startsWith("Galley")).count());
            assertTrue(children(panel).filter(javax.swing.JLabel.class::isInstance)
                    .map(javax.swing.JLabel.class::cast).map(javax.swing.JLabel::getText)
                    .anyMatch("DOCK PRODUCTION"::equals));
        });
    }

    private static LocalGameSession scenario() {
        return new LocalGameSessionFactory((slot, state) -> SaveOperationResult.success(null))
                .newScenario(EvaluationScenario.RESILIENT_EMPIRE);
    }

    private static Stream<Component> children(Container root) {
        return Stream.of(root.getComponents()).flatMap(component -> component instanceof Container container
                ? Stream.concat(Stream.of(component), children(container)) : Stream.of(component));
    }
}

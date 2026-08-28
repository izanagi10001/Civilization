package view.ui;

import controller.session.LocalGameSession;
import controller.session.LocalGameSessionFactory;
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

            assertEquals(1, children(panel).filter(CustomButton.class::isInstance).count());
            assertTrue(session.state().getPlayerTownHall().getProductionQueue().getActiveCommand().isPresent());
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

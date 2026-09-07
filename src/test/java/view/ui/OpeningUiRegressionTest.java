package view.ui;

import controller.GameInitializer;
import controller.save.SaveAvailability;
import controller.session.LocalGameSession;
import controller.session.LocalGameSessionFactory;
import model.game.GameState;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.units.BorderExpander;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import util.save.SaveOperationResult;
import view.assets.AssetManager;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class OpeningUiRegressionTest {
    @BeforeAll
    static void loadAssets() {
        AssetManager.loadMenuAssets();
        AssetManager.loadGameAssets();
    }

    @Test
    void mouseClickOrdersBorderExpanderAndFiveEndTurnsProduceIt() throws Exception {
        LocalGameSession session = session();
        AtomicInteger changes = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> {
            SlidingMenuPanel panel = new SlidingMenuPanel(session, 1280, 800, 330, changes::incrementAndGet);
            JButton button = button(panel, "Border Expander");
            assertTrue(button.isEnabled());
            button.setSize(button.getPreferredSize());
            click(button);
            assertEquals(1, changes.get());
            assertEquals("Border Expander", session.state().getPlayerTownHall().getProductionQueue()
                    .getActiveCommand().orElseThrow().getName());
            assertEquals(35, session.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
            assertEquals(30, session.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
            for (int turn = 0; turn < 5; turn++) {
                JProgressBar progress = children(panel).filter(JProgressBar.class::isInstance)
                        .map(JProgressBar.class::cast).findFirst().orElseThrow();
                assertEquals(turn, progress.getValue());
                session.turns().endTurn();
                panel.refreshProductionList();
            }
            assertEquals(1, session.state().getPlayerUnits().stream().filter(BorderExpander.class::isInstance).count());
            assertTrue(session.state().getNotificationCenter().getNotifications().stream()
                    .anyMatch(notification -> notification.message().contains("Border Expander completed")));
        });
    }

    @Test
    void lockedUnitShowsItsReasonWithoutRequiringHoverAndCannotSpendResources() throws Exception {
        LocalGameSession session = session();
        SwingUtilities.invokeAndWait(() -> {
            SlidingMenuPanel panel = new SlidingMenuPanel(session, 1280, 800, 330, () -> fail("Locked order executed"));
            JButton archer = button(panel, "Archer");
            assertFalse(archer.isEnabled());
            archer.setSize(archer.getPreferredSize());
            click(archer);
            assertTrue(children(panel).filter(JTextArea.class::isInstance).map(JTextArea.class::cast)
                    .anyMatch(detail -> detail.getText().contains("Settlement is required")));
            assertEquals(50, session.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
            assertTrue(session.state().getPlayerTownHall().getProductionQueue().canAcceptCommand());
        });
    }

    @Test
    void hudKeepsAllResourcesAndControlsVisibleAtCommonWindowWidths() throws Exception {
        LocalGameSession session = session();
        SwingUtilities.invokeAndWait(() -> {
            HUDPanel panel = new HUDPanel(session.state(), session.turns(), null, () -> {}, () -> {},
                    () -> {}, () -> {}, () -> SaveAvailability.allowed());
            for (int width : List.of(1024, 1280, 1920)) {
                panel.setSize(width, HUDPanel.HEIGHT);
                layout(panel);
                for (String resource : List.of("Food ", "Wood ", "Stone ", "Iron ")) {
                    JLabel label = children(panel).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                            .filter(candidate -> candidate.getText() != null && candidate.getText().startsWith(resource)
                                    && candidate.getText().contains("/100")).findFirst().orElseThrow();
                    assertContained(panel, label);
                }
                assertContained(panel, button(panel, "PRODUCE"));
                assertContained(panel, button(panel, "END TURN"));
                assertContained(panel, button(panel, "MENU"));
            }
            panel.setSize(1280, HUDPanel.HEIGHT);
            layout(panel);
            BufferedImage preview = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = preview.createGraphics();
            panel.paint(graphics);
            graphics.dispose();
            try {
                Path directory = Files.createDirectories(Path.of("build", "gameplay-preview"));
                ImageIO.write(preview, "png", directory.resolve("hud-1280.png").toFile());
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
        });
    }

    @Test
    void foodHelpExplainsStaffingUpkeepAndRecoveryAndDoesNotAdvanceTheTurn() {
        GameState state = session().state();
        long randomState = state.getRandomSource().getState();
        String text = FoodHelpText.describe(state);
        assertTrue(text.contains("5 Food/Turn"));
        assertTrue(text.contains("4 Food per Worker"));
        assertTrue(text.contains("+3 Wood/Turn"));
        assertTrue(text.contains("Station Worker"));
        assertTrue(text.contains("END TURN"));
        assertTrue(text.contains("Available Farm site:"));
        assertEquals(1, state.getCurrentTurn());
        assertEquals(randomState, state.getRandomSource().getState());
    }

    @Test
    void mineableMountainsUseExistingSinglePeakArtworkAndRangesUseDifferentArtwork() {
        Hex mountain = new Hex(0, 0, 500, TerrainType.MOUNTAIN, ResourceType.IRON);
        assertNotNull(AssetManager.getTerrainAsset(mountain));
        assertSame(AssetManager.getAsset("MOUNTAIN_IRON"), AssetManager.getTerrainAsset(mountain));
        assertNotSame(AssetManager.getAsset("MOUNTAIN_RANGE"), AssetManager.getTerrainAsset(mountain));
        mountain.setResourceType(ResourceType.STONE);
        assertSame(AssetManager.getAsset("MOUNTAIN"), AssetManager.getTerrainAsset(mountain));
        mountain.setTerrainType(TerrainType.MOUNTAIN_RANGE);
        assertNotNull(AssetManager.getTerrainAsset(mountain));
    }

    private static LocalGameSession session() {
        return new LocalGameSessionFactory((slot, state) -> SaveOperationResult.success(null))
                .resume(new GameInitializer().setupNewGame(8101L));
    }

    private static void click(JButton button) {
        long now = System.currentTimeMillis();
        button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_PRESSED, now,
                MouseEvent.BUTTON1_DOWN_MASK, 15, 15, 1, false, MouseEvent.BUTTON1));
        button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_RELEASED, now + 1,
                0, 15, 15, 1, false, MouseEvent.BUTTON1));
    }

    private static JButton button(Container root, String prefix) {
        return children(root).filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(button -> button.getText().startsWith(prefix)).findFirst().orElseThrow();
    }

    private static void assertContained(Container panel, JComponent component) {
        Rectangle bounds = SwingUtilities.convertRectangle(component.getParent(), component.getBounds(), panel);
        assertTrue(new Rectangle(0, 0, panel.getWidth(), panel.getHeight()).contains(bounds),
                component.toString() + " at " + bounds);
        assertTrue(bounds.width >= component.getPreferredSize().width,
                "Clipped control: " + component);
        for (Container ancestor = component.getParent(); ancestor != panel; ancestor = ancestor.getParent()) {
            Rectangle relative = SwingUtilities.convertRectangle(component.getParent(), component.getBounds(), ancestor);
            assertTrue(new Rectangle(0, 0, ancestor.getWidth(), ancestor.getHeight()).contains(relative),
                    "Clipped by " + ancestor.getClass().getSimpleName());
        }
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component component : root.getComponents()) {
            if (component instanceof Container container) layout(container);
        }
    }

    private static Stream<Component> children(Container root) {
        return Stream.of(root.getComponents()).flatMap(component -> component instanceof Container container
                ? Stream.concat(Stream.of(component), children(container)) : Stream.of(component));
    }
}

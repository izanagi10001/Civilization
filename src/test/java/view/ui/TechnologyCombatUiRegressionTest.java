package view.ui;

import controller.session.LocalGameSession;
import controller.session.LocalGameSessionFactory;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Swordsman;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import util.save.SaveOperationResult;
import view.assets.AssetManager;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TechnologyCombatUiRegressionTest {
    @BeforeAll
    static void assets() {
        AssetManager.loadMenuAssets();
        AssetManager.loadGameAssets();
    }

    @Test
    void technologyRequirementsComeFromTheModelAndIncludeBothMines() {
        for (TechnologyType type : TechnologyType.values()) {
            String text = TechnologyHelpText.requirements(type);
            assertTrue(text.contains("Town Hall level " + type.getRequiredTownHallLevel().getNumber()));
            type.getPrerequisites().forEach(prerequisite -> assertTrue(text.contains(prerequisite.getDisplayName())));
            assertFalse(TechnologyHelpText.effect(type).isBlank());
        }
        String steel = TechnologyHelpText.requirements(TechnologyType.STEEL_TOOLS);
        assertTrue(steel.contains("Stone Mining"));
        assertTrue(steel.contains("Iron Mining"));
    }

    @Test
    void menuShowsCostsRequirementsAndDenialReasonsWithoutHoverOrClipping() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LocalGameSession session = session();
            session.state().getPlayerTownHall().upgradeTo(TownHallLevel.SETTLEMENT);
            session.state().getPlayerTownHall().getTreasury().addResource(ResourceType.IRON, 40);
            SlidingMenuPanel panel = new SlidingMenuPanel(session, 1280, 900, 350, () -> {});
            panel.setSize(350, 850);
            layout(panel);
            List<JTextArea> details = children(panel).filter(JTextArea.class::isInstance)
                    .map(JTextArea.class::cast).toList();
            assertTrue(details.stream().anyMatch(detail -> detail.getText().contains("Cost: 40 IRON | 3 Turns")));
            assertTrue(details.stream().anyMatch(detail -> detail.getText().contains("Research first: Stone Mining, Iron Mining")));
            for (JTextArea detail : details) {
                assertTrue(detail.getMaximumSize().height >= detail.getPreferredSize().height);
            }
            JButton steel = children(panel).filter(JButton.class::isInstance).map(JButton.class::cast)
                    .filter(button -> button.getText().equals("Steel Tools")).findFirst().orElseThrow();
            assertFalse(steel.isEnabled());
            steel.doClick();
            assertEquals(40, session.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.IRON));
            JLabel heading = children(panel).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                    .filter(label -> "TECHNOLOGIES".equals(label.getText())).findFirst().orElseThrow();
            JScrollPane scroll = children(panel).filter(JScrollPane.class::isInstance)
                    .map(JScrollPane.class::cast).findFirst().orElseThrow();
            scroll.getViewport().setViewPosition(new Point(0, heading.getY()));
            render(panel, "technology-requirements.png");
        });
    }

    @Test
    void selectedSwordShowsPhysicalHealthAndBattleDurabilitySeparately() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LocalGameSession session = session();
            Hex hex = session.state().getGameMap().getHex(0, 1);
            Swordsman sword = new Swordsman(session.state().getPlayerId(), hex);
            assertTrue(session.state().addUnit(sword));
            sword.applyDamage(20);
            UnitActionPanel panel = new UnitActionPanel(session);
            panel.setSize(340, 350);
            panel.updatePanel(hex, sword, unit -> {}, action -> {});
            layout(panel);
            assertTrue(children(panel).filter(JProgressBar.class::isInstance).map(JProgressBar.class::cast)
                    .anyMatch(bar -> "HP 80 / 100".equals(bar.getString())));
            assertTrue(children(panel).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                    .anyMatch(label -> "Battle hits: 1 / 1".equals(label.getText())));
            assertTrue(children(panel).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                    .anyMatch(label -> "Action Points: 2 / 2".equals(label.getText())));
            render(panel, "swordsman-health-and-combat.png");
        });
    }

    private static LocalGameSession session() {
        OwnerId owner = OwnerId.create();
        Hex townHex = new Hex(0, 0, 500, TerrainType.PLAINS, ResourceType.FOOD);
        Hex armyHex = new Hex(0, 1, 500, TerrainType.PLAINS, ResourceType.FOOD);
        TownHall town = new TownHall(owner, 100, 10);
        assertTrue(town.placeOn(townHex));
        GameState state = new GameState(new GameMap(new Hex[][]{{townHex, armyHex}}), owner,
                new DeterministicRandom(100L), town, List.of());
        return new LocalGameSessionFactory((slot, game) -> SaveOperationResult.success(null)).resume(state);
    }

    private static Stream<Component> children(Container root) {
        return Stream.of(root.getComponents()).flatMap(component -> component instanceof Container container
                ? Stream.concat(Stream.of(component), children(container)) : Stream.of(component));
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) if (child instanceof Container container) layout(container);
    }

    private static void render(JComponent component, String filename) {
        BufferedImage preview = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = preview.createGraphics();
        graphics.setColor(new Color(25, 35, 45));
        graphics.fillRect(0, 0, preview.getWidth(), preview.getHeight());
        component.paint(graphics);
        graphics.dispose();
        try {
            Path folder = Files.createDirectories(Path.of("build", "gameplay-preview"));
            ImageIO.write(preview, "png", folder.resolve(filename).toFile());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}

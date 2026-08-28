package view.map;

import controller.session.LocalGameSessionFactory;
import model.buildings.IronMine;
import model.buildings.LumberMill;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.units.Builder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import util.save.SaveOperationResult;
import view.assets.AssetManager;
import view.math.HexGeometry;
import view.ui.UnitActionPanel;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class HexRenderingRegressionTest {
    @BeforeAll
    static void assets() {
        AssetManager.loadMenuAssets();
        AssetManager.loadGameAssets();
    }

    @Test
    void selectingWithoutDraggingShowsValidMovementTargets() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Hex origin = hex(TerrainType.PLAINS, ResourceType.NONE);
            Hex destination = new Hex(0, 1, 500, TerrainType.MOUNTAIN, ResourceType.IRON);
            destination.setDiscovered(true);
            Builder builder = new Builder(OwnerId.create(), origin);
            GameMapPanel panel = new GameMapPanel(new GameMap(new Hex[][]{{origin, destination}}));
            try {
                panel.setSize(640, 400);
                panel.setSelection(origin, builder, Map.of(destination, 2));
                assertTrue(panel.canShowMovementTarget(destination));
                assertFalse(panel.canShowMovementTarget(origin));
                panel.setSelection(origin, null, Map.of(destination, 2));
                assertFalse(panel.canShowMovementTarget(destination));
            } finally {
                panel.removeNotify();
            }
        });
    }

    @Test
    void mountainDetailsDistinguishResourceSitesFromImpassableRangesAndHideFoggedTiles() {
        Hex iron = hex(TerrainType.MOUNTAIN, ResourceType.IRON);
        String ironText = String.join(" ", HexTileDetails.describe(iron));
        assertTrue(ironText.contains("Mineable Mountain"));
        assertTrue(ironText.contains("2 AP"));
        assertTrue(ironText.contains("IRON"));
        assertTrue(ironText.contains("Iron Mine"));
        Hex range = hex(TerrainType.MOUNTAIN_RANGE, ResourceType.NONE);
        assertNotSame(AssetManager.getTerrainAsset(iron), AssetManager.getTerrainAsset(range));
        assertTrue(String.join(" ", HexTileDetails.describe(range)).contains("BLOCKED"));
        iron.setDiscovered(false);
        assertTrue(HexTileDetails.describe(iron).isEmpty());
    }

    @Test
    void lumberMillImmediatelyTintsForestBrownAndDemolitionRestoresItsAppearance() {
        Hex forest = hex(TerrainType.FOREST, ResourceType.WOOD);
        BufferedImage before = render(forest);
        LumberMill mill = new LumberMill(OwnerId.create());
        assertTrue(mill.placeOn(forest));
        BufferedImage after = render(forest);
        int changedBrownPixels = 0;
        for (int y = 50; y < 170; y++) {
            for (int x = 45; x < 175; x++) {
                Color pixel = new Color(after.getRGB(x, y));
                if (pixel.getRed() > pixel.getGreen() * 1.2 && pixel.getGreen() > pixel.getBlue()
                        && before.getRGB(x, y) != after.getRGB(x, y)) changedBrownPixels++;
            }
        }
        assertTrue(changedBrownPixels > 3000, "Brown improved terrain must be clearly visible");
        assertEquals(TerrainType.FOREST, forest.getTerrainType());
        assertEquals(ResourceType.WOOD, forest.getResourceType());
        assertEquals(500, forest.getResourceCapacity());
        mill.destroy();
        BufferedImage demolished = render(forest);
        for (int y = 0; y < 220; y++) for (int x = 0; x < 220; x++) {
            assertEquals(before.getRGB(x, y), demolished.getRGB(x, y));
        }
    }

    @Test
    void contextualLumberMillActionPrecedesInfrastructureAndShowsChargesAndRequirements() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            OwnerId owner = OwnerId.create();
            Hex forest = hex(TerrainType.FOREST, ResourceType.WOOD);
            Hex townHex = new Hex(0, 1, 0, TerrainType.PLAINS, ResourceType.NONE);
            TownHall town = new TownHall(owner, 100, 10);
            assertTrue(town.placeOn(townHex));
            town.getTreasury().addResource(ResourceType.WOOD, 5);
            Builder builder = new Builder(owner, forest);
            GameState state = new GameState(new GameMap(new Hex[][]{{forest, townHex}}), owner,
                    new DeterministicRandom(5), town, List.of(builder));
            var session = new LocalGameSessionFactory((slot, game) -> SaveOperationResult.success(null)).resume(state);
            UnitActionPanel panel = new UnitActionPanel(session);
            panel.updatePanel(forest, builder, unit -> {}, action -> {});
            List<JButton> buttons = children(panel).filter(JButton.class::isInstance).map(JButton.class::cast).toList();
            assertEquals("Lumber Mill", buttons.get(0).getText());
            assertTrue(buttons.get(0).isEnabled());
            assertTrue(buttons.get(0).getToolTipText().contains("5 Wood"));
            assertTrue(children(panel).filter(JProgressBar.class::isInstance).map(JProgressBar.class::cast)
                    .anyMatch(bar -> "Builds left: 3 / 3".equals(bar.getString())));
            assertTrue(children(panel).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                    .anyMatch(label -> label.getText() != null && label.getText().contains("Third build")));
            panel.setSize(240, 650);
            layout(panel);
            assertTrue(SwingUtilities.convertRectangle(buttons.get(0).getParent(), buttons.get(0).getBounds(), panel).y < 360);
            BufferedImage preview = new BufferedImage(240, 650, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = preview.createGraphics();
            panel.paint(graphics);
            graphics.dispose();
            writePreview(preview, "builder-lumber-actions.png");
        });
    }

    @Test
    void renderTerrainAndImprovementComparisonForVisualReview() {
        Hex iron = hex(TerrainType.MOUNTAIN, ResourceType.IRON);
        Hex stone = hex(TerrainType.MOUNTAIN, ResourceType.STONE);
        Hex range = hex(TerrainType.MOUNTAIN_RANGE, ResourceType.NONE);
        Hex forest = hex(TerrainType.FOREST, ResourceType.WOOD);
        Hex lumber = hex(TerrainType.FOREST, ResourceType.WOOD);
        Hex mine = hex(TerrainType.MOUNTAIN, ResourceType.IRON);
        assertTrue(new LumberMill(OwnerId.create()).placeOn(lumber));
        assertTrue(new IronMine(OwnerId.create()).placeOn(mine));
        BufferedImage preview = new BufferedImage(1320, 245, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = preview.createGraphics();
        graphics.setColor(new Color(25, 35, 45));
        graphics.fillRect(0, 0, preview.getWidth(), preview.getHeight());
        List<Hex> tiles = List.of(iron, stone, range, forest, lumber, mine);
        for (int index = 0; index < tiles.size(); index++) graphics.drawImage(render(tiles.get(index)), index * 220, 8, null);
        graphics.dispose();
        writePreview(preview, "terrain-and-improvements.png");
    }

    private Hex hex(TerrainType terrain, ResourceType resource) {
        Hex hex = new Hex(0, 0, 500, terrain, resource);
        hex.setDiscovered(true);
        hex.setInsideBorder(true);
        return hex;
    }

    private BufferedImage render(Hex hex) {
        BufferedImage image = new BufferedImage(220, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(25, 35, 45));
        graphics.fillRect(0, 0, 220, 220);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Polygon polygon = new HexGeometry(85).getHexagonPolygon(0, 0);
        polygon.translate(110, 105);
        new HexTileRenderer().paint(graphics, hex, polygon, 110, 105);
        if (hex.getBuilding() != null) new BuildingRenderer().paint(graphics, hex.getBuilding(), 110, 105);
        graphics.dispose();
        return image;
    }

    private static void writePreview(BufferedImage image, String name) {
        try {
            Path directory = Files.createDirectories(Path.of("build", "gameplay-preview"));
            ImageIO.write(image, "png", directory.resolve(name).toFile());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component component : root.getComponents()) if (component instanceof Container container) layout(container);
    }

    private static Stream<Component> children(Container root) {
        return Stream.of(root.getComponents()).flatMap(component -> component instanceof Container container
                ? Stream.concat(Stream.of(component), children(container)) : Stream.of(component));
    }
}

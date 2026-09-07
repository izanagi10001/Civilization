package view.map;

import model.buildings.Building;
import model.buildings.Farm;
import model.buildings.IronMine;
import model.buildings.StoneMine;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.units.Worker;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import view.assets.AssetManager;
import view.map.improvement.ImprovementArt;
import view.map.improvement.ImprovementPainter;
import view.math.HexGeometry;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class ImprovementArtRegressionTest {
    private static final Color BACKGROUND = new Color(25, 35, 45);
    private static final List<Site> SITES = List.of(
            new Site("FARM", "Crop rows, barn & silo", TerrainType.PLAINS, ResourceType.FOOD, Farm::new),
            new Site("STONE MINE", "Terraced quarry & cut stone", TerrainType.MOUNTAIN, ResourceType.STONE, StoneMine::new),
            new Site("IRON MINE", "Timber tunnel, rails & ore cart", TerrainType.MOUNTAIN, ResourceType.IRON, IronMine::new));

    @BeforeAll
    static void assets() {
        AssetManager.loadGameAssets();
    }

    @Test
    void eachImprovementChangesTheWholeSiteAndDemolitionRestoresTheOriginalTile() {
        for (Site site : SITES) {
            Hex hex = site.hex(0);
            BufferedImage before = render(hex);
            Building building = site.factory().apply(OwnerId.create());
            assertTrue(building.placeOn(hex));
            BufferedImage after = render(hex);
            assertTrue(differentPixels(before, after) > 8_000, site.name());
            assertEquals(site.terrain(), hex.getTerrainType());
            assertEquals(site.resource(), hex.getResourceType());
            assertEquals(500, hex.getResourceCapacity());
            building.destroy();
            assertEquals(0, differentPixels(before, render(hex)), site.name());
        }
    }

    @Test
    void quarryAndIronMineHaveDistinctGroundColorsAndStructures() {
        Building quarry = SITES.get(1).build(0);
        Building iron = SITES.get(2).build(0);
        ImprovementPainter stoneArt = ImprovementArt.forBuilding(quarry);
        ImprovementPainter ironArt = ImprovementArt.forBuilding(iron);
        assertNotEquals(stoneArt.groundTint(), ironArt.groundTint());
        assertNotEquals(stoneArt.getClass(), ironArt.getClass());
        assertTrue(differentPixels(renderStructure(quarry, false), renderStructure(iron, false)) > 2_000);
    }

    @Test
    void depletedSitesKeepTheirBuildingsButRemoveCropAndOreDecorations() {
        for (Site site : SITES) {
            Building building = site.build(0);
            Hex hex = building.getCurrentHex();
            BufferedImage stocked = renderStructure(building, false);
            BufferedImage empty = renderStructure(building, true);
            assertTrue(differentPixels(stocked, empty) > 70, site.name());
            hex.setResourceCapacity(0);
            BufferedImage first = render(hex);
            assertEquals(0, differentPixels(first, render(hex)));
            assertTrue(building.isActive());
            assertSame(building, hex.getBuilding());
            assertEquals(site.resource(), hex.getResourceType());
            assertEquals(0, hex.getResourceCapacity());
            assertTrue(String.join(" ", HexTileDetails.describe(hex)).contains("0"));
        }
    }

    @Test
    void paintingCannotChangeSerializedGameStateResourcesWorkersOrRandomness() throws Exception {
        OwnerId owner = OwnerId.create();
        Hex townHex = new Hex(0, 0, 0, TerrainType.PLAINS, ResourceType.NONE);
        TownHall town = new TownHall(owner, 100, 10);
        assertTrue(town.placeOn(townHex));
        Hex[] row = new Hex[]{townHex, SITES.get(0).hex(1), SITES.get(1).hex(2), SITES.get(2).hex(3)};
        for (int index = 0; index < SITES.size(); index++) {
            assertTrue(SITES.get(index).factory().apply(owner).placeOn(row[index + 1]));
        }
        Worker worker = new Worker(owner, row[1]);
        assertTrue(row[1].getBuilding().stationWorker(worker, 1));
        town.getTreasury().addResource(ResourceType.FOOD, 42);
        GameState state = new GameState(new GameMap(new Hex[][]{row}), owner,
                new DeterministicRandom(288_026L), town, List.of(worker));
        byte[] before = serialize(state);
        for (int frame = 0; frame < 12; frame++) for (Hex hex : row) render(hex);
        assertArrayEquals(before, serialize(state));
        GameState restored;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(before))) {
            restored = (GameState) input.readObject();
        }
        for (int column = 1; column < row.length; column++) {
            assertEquals(0, differentPixels(render(row[column]), render(restored.getGameMap().getHex(0, column))));
        }
    }

    @Test
    void buildingsRemainHiddenInUndiscoveredHexes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Site site : SITES) {
                Building building = site.build(0);
                Hex hex = building.getCurrentHex();
                hex.setDiscovered(false);
                GameMapPanel panel = new GameMapPanel(new GameMap(new Hex[][]{{hex}}));
                try {
                    panel.setSize(320, 260);
                    BufferedImage hiddenBuilding = renderPanel(panel);
                    building.destroy();
                    assertEquals(0, differentPixels(hiddenBuilding, renderPanel(panel)), site.name());
                    assertFalse(hex.isDiscovered());
                } finally {
                    panel.removeNotify();
                }
            }
        });
    }

    @Test
    void groundDetailsAreClippedAndStructurePaintPreservesTheCallersGraphics() {
        for (Site site : SITES) {
            Building building = site.build(0);
            BufferedImage tile = render(building.getCurrentHex());
            Polygon hexagon = polygon();
            for (int y = 0; y < 220; y++) for (int x = 0; x < 220; x++) {
                if (!hexagon.intersects(x - 3, y - 3, 6, 6)) {
                    assertEquals(BACKGROUND.getRGB(), tile.getRGB(x, y), site.name() + " escaped its hex");
                }
            }
            Graphics2D graphics = tile.createGraphics();
            try {
                graphics.setColor(Color.MAGENTA);
                BasicStroke stroke = new BasicStroke(7f);
                graphics.setStroke(stroke);
                var transform = graphics.getTransform();
                new BuildingRenderer().paint(graphics, building, 110, 105);
                assertEquals(Color.MAGENTA, graphics.getColor());
                assertEquals(stroke, graphics.getStroke());
                assertEquals(transform, graphics.getTransform());
            } finally {
                graphics.dispose();
            }
        }
    }

    @Test
    void generatedFarmArtHasNoOpaqueWhiteImageRectangleAndKeepsTheOriginalAsset() {
        BufferedImage original = AssetManager.getAsset("FARM");
        assertNotNull(original);
        int[] originalPixels = original.getRGB(0, 0, original.getWidth(), original.getHeight(), null, 0, original.getWidth());
        BufferedImage structure = renderStructure(SITES.get(0).build(0), false);
        assertEquals(0, new Color(structure.getRGB(0, 0), true).getAlpha());
        int opaqueWhite = 0;
        for (int y = 50; y < 150; y++) for (int x = 40; x < 180; x++) {
            Color pixel = new Color(structure.getRGB(x, y), true);
            if (pixel.getAlpha() > 240 && pixel.getRed() > 245 && pixel.getGreen() > 245 && pixel.getBlue() > 245) opaqueWhite++;
        }
        assertEquals(0, opaqueWhite);
        assertSame(original, AssetManager.getAsset("FARM"));
        assertArrayEquals(originalPixels,
                original.getRGB(0, 0, original.getWidth(), original.getHeight(), null, 0, original.getWidth()));
    }

    @Test
    void renderFarmAndMinePreviewForVisualReview() throws Exception {
        BufferedImage preview = new BufferedImage(960, 384, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = preview.createGraphics();
        graphics.setColor(BACKGROUND);
        graphics.fillRect(0, 0, preview.getWidth(), preview.getHeight());
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setFont(new Font("SansSerif", Font.BOLD, 23));
        graphics.setColor(new Color(241, 222, 172));
        graphics.drawString("FARMS & MINES", 28, 37);
        graphics.setFont(new Font("SansSerif", Font.PLAIN, 13));
        graphics.setColor(new Color(180, 197, 207));
        graphics.drawString("Distinct sites, shared handcrafted style", 28, 60);
        for (int index = 0; index < SITES.size(); index++) {
            Site site = SITES.get(index);
            int x = 16 + index * 314;
            graphics.setColor(new Color(33, 46, 55));
            graphics.fillRoundRect(x, 82, 300, 280, 18, 18);
            graphics.drawImage(render(site.build(0).getCurrentHex()), x + 40, 92, null);
            graphics.setFont(new Font("SansSerif", Font.BOLD, 15));
            graphics.setColor(new Color(241, 222, 172));
            centered(graphics, site.name(), x + 150, 325);
            graphics.setFont(new Font("SansSerif", Font.PLAIN, 12));
            graphics.setColor(new Color(180, 197, 207));
            centered(graphics, site.description(), x + 150, 346);
        }
        graphics.dispose();
        Path directory = Files.createDirectories(Path.of("build", "gameplay-preview"));
        assertTrue(ImageIO.write(preview, "png", directory.resolve("farm-and-mines.png").toFile()));
    }

    private static BufferedImage render(Hex hex) {
        BufferedImage image = new BufferedImage(220, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(BACKGROUND);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        new HexTileRenderer().paint(graphics, hex, polygon(), 110, 105);
        new BuildingRenderer().paint(graphics, hex.getBuilding(), 110, 105);
        graphics.dispose();
        return image;
    }

    private static BufferedImage renderStructure(Building building, boolean exhausted) {
        BufferedImage image = new BufferedImage(220, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.translate(110, 105);
        ImprovementArt.forBuilding(building).paintStructure(graphics, exhausted);
        graphics.dispose();
        return image;
    }

    private static BufferedImage renderPanel(GameMapPanel panel) {
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        panel.paint(graphics);
        graphics.dispose();
        return image;
    }

    private static Polygon polygon() {
        Polygon polygon = new HexGeometry(85).getHexagonPolygon(0, 0);
        polygon.translate(110, 105);
        return polygon;
    }

    private static int differentPixels(BufferedImage first, BufferedImage second) {
        int count = 0;
        for (int y = 0; y < first.getHeight(); y++) for (int x = 0; x < first.getWidth(); x++) {
            if (first.getRGB(x, y) != second.getRGB(x, y)) count++;
        }
        return count;
    }

    private static byte[] serialize(Object value) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(value);
        }
        return bytes.toByteArray();
    }

    private static void centered(Graphics2D graphics, String text, int x, int baseline) {
        graphics.drawString(text, x - graphics.getFontMetrics().stringWidth(text) / 2, baseline);
    }

    private record Site(String name, String description, TerrainType terrain, ResourceType resource,
                        Function<OwnerId, Building> factory) {
        Hex hex(int column) {
            Hex hex = new Hex(0, column, 500, terrain, resource);
            hex.setInsideBorder(true);
            hex.setDiscovered(true);
            return hex;
        }

        Building build(int column) {
            Building building = factory.apply(OwnerId.create());
            assertTrue(building.placeOn(hex(column)));
            return building;
        }
    }
}

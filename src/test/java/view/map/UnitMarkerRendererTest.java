package view.map;

import model.entity.OwnerId;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.units.Bear;
import model.units.Builder;
import model.units.FishingBoat;
import model.units.Galley;
import model.units.Pirate;
import model.units.Swordsman;
import model.units.Unit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import view.assets.AssetManager;

import java.awt.Graphics2D;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnitMarkerRendererTest {
    @BeforeAll
    static void loadAssets() {
        AssetManager.loadGameAssets();
    }

    @Test
    void generatedPinHasTrueTransparencyAndRendersAsAMarker() {
        BufferedImage frame = AssetManager.getAsset("UNIT_PIN_FRAME");
        assertNotNull(frame);
        assertTrue(frame.getColorModel().hasAlpha());
        assertEquals(0, frame.getRGB(0, 0) >>> 24);

        BufferedImage canvas = new BufferedImage(90, 90, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = canvas.createGraphics();
        new UnitMarkerRenderer().paint(graphics, new Builder(OwnerId.create(), land()), 45, 46, true, true);
        graphics.dispose();
        int painted = 0;
        for (int y = 0; y < canvas.getHeight(); y++) for (int x = 0; x < canvas.getWidth(); x++) {
            if ((canvas.getRGB(x, y) >>> 24) != 0) painted++;
        }
        assertTrue(painted > 900);
    }

    @Test
    void unitKindsKeepDistinctReadableGlyphs() {
        UnitMarkerRenderer renderer = new UnitMarkerRenderer();
        assertEquals("BU", renderer.glyphFor(new Builder(OwnerId.create(), land())));
        assertEquals("BR", renderer.glyphFor(bear()));
        assertNotEquals(renderer.glyphFor(new Builder(OwnerId.create(), land())),
                renderer.glyphFor(bear()));
    }

    @Test
    void renderUnitPinGalleryForVisualReview() {
        List<Unit> units = List.of(
                new Builder(OwnerId.create(), land()),
                new Swordsman(OwnerId.create(), land()),
                bear(),
                new FishingBoat(OwnerId.create(), sea()),
                new Galley(OwnerId.create(), sea()),
                new Pirate(OwnerId.create(), sea()));
        BufferedImage canvas = new BufferedImage(540, 110, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = canvas.createGraphics();
        graphics.setColor(new Color(34, 50, 58));
        graphics.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        UnitMarkerRenderer renderer = new UnitMarkerRenderer();
        for (int index = 0; index < units.size(); index++) {
            renderer.paint(graphics, units.get(index), 45 + index * 90, 54, index < 4, index == 0);
        }
        graphics.dispose();
        try {
            Path directory = Files.createDirectories(Path.of("build", "gameplay-preview"));
            assertTrue(ImageIO.write(canvas, "png", directory.resolve("unit-pin-gallery.png").toFile()));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Hex land() {
        return new Hex(0, 0, 0, TerrainType.PLAINS, ResourceType.NONE);
    }

    private static Hex sea() {
        return new Hex(0, 0, 500, TerrainType.SEA, ResourceType.FOOD);
    }

    private static Bear bear() {
        Hex hex = land();
        return new Bear(OwnerId.create(), hex, hex);
    }
}

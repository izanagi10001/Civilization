package view.map;

import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import view.math.HexGeometry;

import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InfrastructureEffectsRegressionTest {
    @Test
    void roadBridgeAndWallRenderAsDistinctVisibleInfrastructure() {
        Hex first = hex(0, 0);
        Hex second = hex(0, 1);
        GameMap map = new GameMap(new Hex[][]{{first, second}});
        OwnerId owner = OwnerId.create();
        assertTrue(new Road(owner).placeOn(first));
        assertTrue(new Road(owner).placeOn(second));
        var edge = map.getEdge(first, second).orElseThrow();
        edge.setRiver(true);
        assertTrue(edge.placeWall(new Wall(owner), first));

        BufferedImage image = new BufferedImage(500, 360, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.translate(150, 160);
        new InfrastructureRenderer().paint(graphics, map, new HexGeometry(85));
        graphics.dispose();

        assertTrue(opaquePixels(image) > 650);
        assertTrue(pixelsMatching(image, 120, 85, 45, 70) > 80, "road earth colors must be visible");
        assertTrue(pixelsMatching(image, 150, 150, 150, 85) > 60, "wall stone colors must be visible");
        assertTrue(pixelsMatching(image, 45, 145, 210, 90) > 25, "river colors must be visible");
    }

    @Test
    void floodAndEarthquakeFramesAreAnimatedAndRemainInsideMapArt() {
        Hex center = hex(0, 0);
        GameMap map = new GameMap(new Hex[][]{{center}});
        HexGeometry geometry = new HexGeometry(85);
        Polygon[][] polygons = {{geometry.getHexagonPolygon(0, 0)}};
        MapPosition position = new MapPosition(0, 0);
        DisasterEffectRenderer renderer = new DisasterEffectRenderer();

        DisasterEvent flood = new DisasterEvent(8, DisasterType.FLOOD, position, List.of(position), true);
        BufferedImage floodStart = render(renderer, flood, map, polygons, geometry, 0);
        BufferedImage floodLater = render(renderer, flood, map, polygons, geometry, 480);
        assertTrue(opaquePixels(floodStart) > 8_000);
        assertTrue(differentPixels(floodStart, floodLater) > 150);

        DisasterEvent quake = new DisasterEvent(8, DisasterType.EARTHQUAKE, position, List.of(position), true);
        BufferedImage quakeStart = render(renderer, quake, map, polygons, geometry, 0);
        BufferedImage quakeLater = render(renderer, quake, map, polygons, geometry, 240);
        assertTrue(opaquePixels(quakeStart) > 400);
        assertTrue(differentPixels(quakeStart, quakeLater) > 70);
        assertNotEquals(floodStart.getRGB(180, 160), quakeStart.getRGB(180, 160));
    }

    private static BufferedImage render(DisasterEffectRenderer renderer, DisasterEvent event, GameMap map,
                                        Polygon[][] polygons, HexGeometry geometry, long elapsedMillis) {
        BufferedImage image = new BufferedImage(360, 320, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.translate(180, 160);
        renderer.paint(graphics, event, map, polygons, geometry, elapsedMillis);
        graphics.dispose();
        return image;
    }

    private static Hex hex(int row, int column) {
        Hex hex = new Hex(row, column, 500, TerrainType.PLAINS, ResourceType.FOOD);
        hex.setDiscovered(true);
        return hex;
    }

    private static int opaquePixels(BufferedImage image) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if ((image.getRGB(x, y) >>> 24) != 0) count++;
        }
        return count;
    }

    private static int differentPixels(BufferedImage first, BufferedImage second) {
        int count = 0;
        for (int y = 0; y < first.getHeight(); y++) for (int x = 0; x < first.getWidth(); x++) {
            if (first.getRGB(x, y) != second.getRGB(x, y)) count++;
        }
        return count;
    }

    private static int pixelsMatching(BufferedImage image, int red, int green, int blue, int tolerance) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int rgb = image.getRGB(x, y);
            if ((rgb >>> 24) == 0) continue;
            int distance = Math.abs((rgb >> 16 & 255) - red)
                    + Math.abs((rgb >> 8 & 255) - green)
                    + Math.abs((rgb & 255) - blue);
            if (distance <= tolerance) count++;
        }
        return count;
    }
}

package view.map;

import model.buildings.LumberMill;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import view.assets.AssetManager;
import view.map.improvement.ImprovementArt;
import view.map.improvement.ImprovementPainter;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

public final class HexTileRenderer {
    private final VolcanoTerrainPainter volcanoPainter = new VolcanoTerrainPainter();

    public void paint(Graphics2D graphics, Hex hex, Polygon polygon, int centerX, int centerY) {
        ImprovementPainter improvement = ImprovementArt.forBuilding(hex.getBuilding());
        Graphics2D tile = (Graphics2D) graphics.create();
        try {
            tile.clip(polygon);
            tile.setColor(terrainColor(hex.getTerrainType()));
            tile.fillPolygon(polygon);
            Rectangle bounds = polygon.getBounds();
            int width = (int) (bounds.width * 1.45);
            int height = (int) (bounds.height * 1.45);
            BufferedImage image = AssetManager.getTerrainAsset(hex);
            if (image != null) tile.drawImage(image, centerX - width / 2, centerY - height / 2, width, height, null);
            if (hex.getTerrainType() == TerrainType.VOLCANO) volcanoPainter.paint(tile, centerX, centerY);
            if (hex.isInsideBorder()) {
                tile.setColor(new Color(15, 210, 250, 45));
                tile.fillPolygon(polygon);
            }
            if (hex.getBuilding() instanceof LumberMill) {
                tile.setColor(new Color(133, 76, 34, 190));
                tile.fillPolygon(polygon);
            }
            if (improvement != null) {
                tile.setColor(improvement.groundTint());
                tile.fillPolygon(polygon);
                Graphics2D ground = (Graphics2D) tile.create();
                try {
                    ground.translate(centerX, centerY);
                    improvement.paintGround(ground, hex.getResourceCapacity() <= 0);
                } finally {
                    ground.dispose();
                }
            }
            if (hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE) {
                tile.setColor(new Color(28, 30, 42, 115));
                tile.fillPolygon(polygon);
                tile.setColor(new Color(220, 90, 80, 170));
                tile.setStroke(new BasicStroke(3f));
                tile.drawLine(centerX - 16, centerY - 16, centerX + 16, centerY + 16);
                tile.drawLine(centerX - 16, centerY + 16, centerX + 16, centerY - 16);
            }
        } finally {
            tile.dispose();
        }
        graphics.setColor(new Color(30, 25, 20, 160));
        graphics.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawPolygon(polygon);
        if (hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE) {
            badge(graphics, "BLOCKED RANGE", centerX, centerY + 42, new Color(255, 170, 155));
        } else if (hex.getTerrainType() == TerrainType.VOLCANO) {
            badge(graphics, "ACTIVE VOLCANO", centerX, centerY + 42, new Color(255, 175, 85));
        } else {
            ResourceType resource = hex.getResourceType();
            if (resource != null && resource != ResourceType.NONE) {
                badge(graphics, resource.name() + (hex.getResourceCapacity() <= 0 ? " EMPTY" : ""),
                        centerX, centerY - 55, new Color(245, 230, 160));
                BufferedImage icon = AssetManager.getAsset("ICON_" + resource.name());
                if (icon != null) {
                    int iconY = centerY - (improvement == null ? 35 : 77);
                    graphics.drawImage(icon, centerX - 10, iconY, 20, 20, null);
                }
            }
            if (hex.getTerrainType() == TerrainType.MOUNTAIN && hex.getBuilding() == null) {
                badge(graphics, "MINEABLE · " + TerrainType.MOUNTAIN.getMovementCost() + " AP",
                        centerX, centerY + 46, new Color(185, 245, 210));
            }
        }
    }

    static void badge(Graphics2D graphics, String text, int centerX, int top, Color foreground) {
        graphics.setFont(new Font("SansSerif", Font.BOLD, 10));
        int width = graphics.getFontMetrics().stringWidth(text);
        graphics.setColor(new Color(22, 27, 31, 235));
        graphics.fillRoundRect(centerX - width / 2 - 6, top, width + 12, 18, 8, 8);
        graphics.setColor(foreground);
        graphics.drawString(text, centerX - width / 2, top + 13);
    }

    private Color terrainColor(TerrainType terrain) {
        return switch (terrain) {
            case MOUNTAIN -> new Color(110, 115, 120);
            case MOUNTAIN_RANGE -> new Color(65, 70, 78);
            case VOLCANO -> new Color(72, 48, 42);
            case FOREST -> new Color(30, 65, 30);
            case GRASSLAND -> new Color(55, 120, 50);
            case COAST -> new Color(210, 185, 105);
            case SEA -> new Color(30, 105, 165);
            default -> new Color(155, 140, 75);
        };
    }
}

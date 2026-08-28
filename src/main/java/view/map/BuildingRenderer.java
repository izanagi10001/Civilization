package view.map;

import model.buildings.Building;
import model.buildings.LumberMill;
import model.buildings.TownHall;
import view.assets.AssetManager;
import view.map.improvement.ImprovementArt;
import view.map.improvement.ImprovementPainter;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Locale;

public final class BuildingRenderer {
    public void paint(Graphics2D graphics, Building building, int centerX, int centerY) {
        if (building == null || !building.isActive()) return;
        ImprovementPainter improvement = ImprovementArt.forBuilding(building);
        BufferedImage image = AssetManager.getAsset(building.getClass().getSimpleName().toUpperCase(Locale.ROOT));
        Graphics2D drawing = (Graphics2D) graphics.create();
        try {
            drawing.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (improvement != null) {
                Graphics2D structure = (Graphics2D) drawing.create();
                try {
                    structure.translate(centerX, centerY);
                    boolean exhausted = building.getCurrentHex() != null
                            && building.getCurrentHex().getResourceCapacity() <= 0;
                    improvement.paintStructure(structure, exhausted);
                } finally {
                    structure.dispose();
                }
            } else if (image != null) {
                int width = building instanceof TownHall ? 100 : 80;
                int height = building instanceof TownHall ? 100 : 60;
                drawing.drawImage(image, centerX - width / 2, centerY - height / 2, width, height, null);
            } else if (building instanceof LumberMill) {
                paintLumberMill(drawing, centerX, centerY);
            } else {
                paintWorkshop(drawing, centerX, centerY, new Color(160, 120, 75));
            }
            if (!(building instanceof TownHall)) {
                String name = improvement != null ? improvement.label()
                        : building instanceof LumberMill ? "LUMBER MILL"
                        : building.getClass().getSimpleName();
                HexTileRenderer.badge(drawing, name, centerX, centerY + 48, new Color(255, 232, 180));
            }
        } finally {
            drawing.dispose();
        }
    }

    private void paintLumberMill(Graphics2D graphics, int x, int y) {
        paintWorkshop(graphics, x - 8, y - 4, new Color(183, 122, 62));
        graphics.setStroke(new BasicStroke(2f));
        for (int index = 0; index < 3; index++) {
            int logY = y + 13 + index * 8;
            graphics.setColor(new Color(84, 44, 23));
            graphics.fillRoundRect(x + 8, logY, 36, 9, 7, 7);
            graphics.setColor(new Color(223, 176, 104));
            graphics.fillOval(x + 7, logY, 10, 9);
            graphics.setColor(new Color(120, 72, 34));
            graphics.drawOval(x + 9, logY + 2, 5, 5);
        }
        graphics.setColor(new Color(220, 225, 219));
        graphics.fillOval(x + 15, y - 11, 21, 21);
        graphics.setColor(new Color(61, 70, 66));
        graphics.drawOval(x + 15, y - 11, 21, 21);
        graphics.drawLine(x + 25, y - 9, x + 25, y + 8);
    }

    private void paintWorkshop(Graphics2D graphics, int x, int y, Color wallColor) {
        graphics.setColor(wallColor);
        graphics.fillRect(x - 29, y - 12, 58, 42);
        graphics.setColor(new Color(77, 43, 27));
        graphics.fillPolygon(new Polygon(new int[]{x - 37, x, x + 37}, new int[]{y - 12, y - 36, y - 12}, 3));
        graphics.setColor(new Color(36, 29, 24));
        graphics.fillRect(x - 8, y + 6, 16, 24);
        graphics.setColor(new Color(242, 210, 116));
        graphics.fillRect(x - 23, y - 5, 11, 11);
    }
}

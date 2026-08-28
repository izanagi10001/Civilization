package view.map;

import model.buildings.Building;
import model.buildings.IronMine;
import model.buildings.LumberMill;
import model.buildings.StoneMine;
import model.buildings.TownHall;
import view.assets.AssetManager;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.util.Locale;

public final class BuildingRenderer {
    public void paint(Graphics2D graphics, Building building, int centerX, int centerY) {
        BufferedImage image = AssetManager.getAsset(building.getClass().getSimpleName().toUpperCase(Locale.ROOT));
        Graphics2D drawing = (Graphics2D) graphics.create();
        try {
            if (image != null) {
                int width = building instanceof TownHall ? 100 : 80;
                int height = building instanceof TownHall ? 100 : 60;
                drawing.drawImage(image, centerX - width / 2, centerY - height / 2, width, height, null);
            } else if (building instanceof LumberMill) {
                paintLumberMill(drawing, centerX, centerY);
            } else if (building instanceof StoneMine || building instanceof IronMine) {
                paintMine(drawing, centerX, centerY, building instanceof IronMine);
            } else {
                paintWorkshop(drawing, centerX, centerY, new Color(160, 120, 75));
            }
            if (!(building instanceof TownHall)) {
                String name = building instanceof LumberMill ? "LUMBER MILL"
                        : building instanceof StoneMine ? "STONE MINE"
                        : building instanceof IronMine ? "IRON MINE"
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

    private void paintMine(Graphics2D graphics, int x, int y, boolean iron) {
        graphics.setColor(new Color(63, 55, 48));
        graphics.fillRoundRect(x - 24, y - 18, 48, 49, 28, 28);
        graphics.setColor(new Color(15, 18, 22));
        graphics.fillRect(x - 17, y - 9, 34, 39);
        graphics.setColor(new Color(149, 100, 57));
        graphics.fillRect(x - 25, y - 21, 8, 53);
        graphics.fillRect(x + 17, y - 21, 8, 53);
        graphics.fillRect(x - 29, y - 24, 58, 9);
        graphics.setStroke(new BasicStroke(3f));
        graphics.setColor(new Color(180, 180, 171));
        graphics.drawLine(x - 9, y + 15, x - 19, y + 41);
        graphics.drawLine(x + 9, y + 15, x + 19, y + 41);
        graphics.setColor(iron ? new Color(152, 86, 62) : new Color(168, 179, 188));
        graphics.fillPolygon(new Polygon(new int[]{x + 22, x + 43, x + 38, x + 19},
                new int[]{y + 7, y + 17, y + 32, y + 29}, 4));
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

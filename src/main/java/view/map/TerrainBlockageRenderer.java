package view.map;

import model.climate.DisasterType;
import model.climate.TerrainBlockage;
import model.map.GameMap;
import model.map.Hex;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;

final class TerrainBlockageRenderer {
    void paint(Graphics2D graphics, TerrainBlockage blockage, GameMap map, Polygon[][] polygons,
               int currentTurn) {
        Hex hex = map.getHex(blockage.position().row(), blockage.position().column());
        if (hex == null || !hex.isDiscovered()) return;
        Polygon polygon = polygons[hex.getRow()][hex.getCol()];
        int centerX = polygon.getBounds().x + polygon.getBounds().width / 2;
        int centerY = polygon.getBounds().y + polygon.getBounds().height / 2;
        Graphics2D drawing = (Graphics2D) graphics.create();
        try {
            drawing.clip(polygon);
            if (blockage.cause() == DisasterType.VOLCANIC_ERUPTION) {
                drawing.setColor(new Color(48, 32, 29, 175));
                drawing.fillPolygon(polygon);
                drawing.setColor(new Color(245, 68, 24, 225));
                drawing.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                drawing.drawLine(centerX - 40, centerY - 20, centerX - 8, centerY + 4);
                drawing.drawLine(centerX - 8, centerY + 4, centerX + 38, centerY + 25);
                drawing.drawLine(centerX + 2, centerY - 31, centerX - 8, centerY + 4);
            } else {
                drawing.setColor(new Color(225, 240, 250, 188));
                drawing.fillPolygon(polygon);
                drawing.setColor(new Color(115, 132, 145, 230));
                for (int index = 0; index < 6; index++) {
                    int x = centerX - 35 + index * 14;
                    drawing.fillOval(x, centerY - 8 + index % 2 * 13, 9, 7);
                }
            }
        } finally {
            drawing.dispose();
        }
        int turns = Math.max(1, blockage.blockedThroughTurn() - currentTurn + 1);
        HexTileRenderer.badge(graphics, "BLOCKED · " + turns + "T", centerX, centerY + 40,
                new Color(255, 215, 155));
    }
}

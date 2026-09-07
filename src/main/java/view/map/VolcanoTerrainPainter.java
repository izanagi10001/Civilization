package view.map;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;

final class VolcanoTerrainPainter {
    void paint(Graphics2D graphics, int centerX, int centerY) {
        Polygon cone = new Polygon(
                new int[]{centerX - 42, centerX - 18, centerX + 16, centerX + 44},
                new int[]{centerY + 34, centerY - 15, centerY - 18, centerY + 34}, 4);
        graphics.setColor(new Color(45, 38, 36, 225));
        graphics.fillPolygon(cone);
        graphics.setColor(new Color(250, 70, 25, 230));
        graphics.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawLine(centerX - 15, centerY - 13, centerX + 15, centerY - 15);
        graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawLine(centerX + 3, centerY - 10, centerX - 5, centerY + 23);
        graphics.drawLine(centerX - 5, centerY + 23, centerX + 13, centerY + 35);
        graphics.setColor(new Color(255, 192, 55, 230));
        graphics.drawLine(centerX + 2, centerY - 11, centerX - 4, centerY + 17);
        graphics.setColor(new Color(62, 58, 63, 190));
        graphics.fillOval(centerX - 19, centerY - 44, 27, 19);
        graphics.fillOval(centerX - 5, centerY - 58, 34, 25);
    }
}

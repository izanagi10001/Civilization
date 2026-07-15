package view2;

import model.map.Hex;
import model.units.Unit;

import java.awt.*;

public class MapRenderer {
    private final HexGeometry geometry;

    public MapRenderer(HexGeometry geometry) {
        this.geometry = geometry;
    }

    public void render(Graphics2D g2d, Hex hex, int col, int row) {
        Polygon poly = geometry.getHexagonPolygon(col, row);
        double centerX = geometry.getPixelX(col, row);
        double centerY = geometry.getPixelY(col, row);

        g2d.setColor(getTerrainColor(hex));
        g2d.fill(poly);
        g2d.setColor(new Color(20, 40, 20));
        g2d.draw(poly);

        if (hex.getBuilding() != null) {
            g2d.setColor(new Color(255, 215, 0));
            g2d.fillRect((int)centerX - 10, (int)centerY - 10, 20, 20);
        }

        // رسم یونیت
        if (hex.getUnit() != null) {
            Unit unit = hex.getUnit();
            g2d.setColor(new Color(50, 150, 255));
            g2d.fillOval((int)centerX - 12, (int)centerY - 12, 25, 25);
            g2d.setColor(Color.BLACK);
            g2d.drawOval((int)centerX - 12, (int)centerY - 12, 25, 25);

            // اضافه کردن حرف اول (Label)
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("Arial", Font.BOLD, 14));
            String initial = unit.getClass().getSimpleName().substring(0, 1);

            FontMetrics fm = g2d.getFontMetrics();
            int textX = (int)centerX - fm.stringWidth(initial) / 2;
            int textY = (int)centerY + fm.getAscent() / 2 - 2;
            g2d.drawString(initial, textX, textY);
        }
    }

    private Color getTerrainColor(Hex hex) {
        String type = hex.getTerrainType() != null ? hex.getTerrainType().name() : "GRASSLAND";
        return switch (type) {
            case "FOREST" -> new Color(39, 78, 19);
            case "MOUNTAIN" -> new Color(100, 100, 100);
            case "PLAIN" -> new Color(200, 180, 100);
            default -> new Color(106, 168, 79);
        };
    }
}
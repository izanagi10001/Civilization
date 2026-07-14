package view.math;

import java.awt.Polygon;

public class HexGeometry {

    private final double radius;
    private final double width;
    private final double height;
    private final double horizSpacing;
    private final double vertSpacing;

    public HexGeometry(double radius) {
        this.radius = radius;
        this.width = Math.sqrt(3) * radius;
        this.height = 2 * radius;
        this.horizSpacing = width;
        this.vertSpacing = height * 0.75;
    }

    public Polygon getHexagonPolygon(int col, int row) {
        double centerX = getPixelX(col, row);
        double centerY = getPixelY(col, row);

        Polygon polygon = new Polygon();
        for (int i = 0; i < 6; i++) {
            double angle_deg = 60 * i - 30;
            double angle_rad = Math.PI / 180 * angle_deg;
            int x = (int) Math.round(centerX + radius * Math.cos(angle_rad));
            int y = (int) Math.round(centerY + radius * Math.sin(angle_rad));
            polygon.addPoint(x, y);
        }
        return polygon;
    }

    public double getPixelX(int col, int row) {
        double x = col * horizSpacing;
        if (row % 2 == 1) {
            x += horizSpacing / 2.0;
        }
        return x;
    }

    public double getPixelY(int col, int row) {
        return row * vertSpacing;
    }

    public int getWidth() {
        return (int) width;
    }

    public int getHeight() {
        return (int) height;
    }
}
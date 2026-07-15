package view2;

import java.awt.Polygon;

public class HexGeometry {

    private final double radius;
    private final double width;
    private final double height;

    public HexGeometry(double radius) {
        this.radius = radius;
        this.width = Math.sqrt(3) * radius;
        this.height = 2 * radius;
    }

    public double getWidth() {
        return width;
    }

    public double getHeight() {
        return height;
    }

    public double getPixelX(int col, int row) {
        return (col * width) + ((row % 2 == 1) ? (width / 2) : 0);
    }

    public double getPixelY(int col, int row) {
        return row * height * 0.75;
    }

    public Polygon getHexagonPolygon(int col, int row) {
        double cx = getPixelX(col, row);
        double cy = getPixelY(col, row);
        Polygon polygon = new Polygon();

        for (int i = 0; i < 6; i++) {
            double angle_deg = 60 * i - 30;
            double angle_rad = Math.PI / 180 * angle_deg;
            int x = (int) Math.round(cx + radius * Math.cos(angle_rad));
            int y = (int) Math.round(cy + radius * Math.sin(angle_rad));
            polygon.addPoint(x, y);
        }
        return polygon;
    }
}
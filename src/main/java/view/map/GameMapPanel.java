package view.map;

import controller.action.CameraManager;
import model.map.GameMap;
import model.map.Hex;
import view.math.HexGeometry;
import view.renderer.GameRenderer;
import view.renderer.HexRenderer;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;

public class GameMapPanel extends JPanel {

    private final GameMap gameMap;
    private final HexGeometry hexGeometry;
    private final CameraManager cameraManager;
    private final HexRenderer hexRenderer;

    private double cameraX;
    private double cameraY;

    public GameMapPanel(GameMap gameMap, CameraManager cameraManager) {
        this.gameMap = gameMap;
        this.cameraManager = cameraManager;
        this.hexGeometry = new HexGeometry(50.0);
        this.hexRenderer = new HexRenderer();
        setBackground(Color.BLACK);

        int centerRow = gameMap.getGrid().length / 2;
        int centerCol = gameMap.getGrid()[0].length / 2;
        this.cameraX = hexGeometry.getPixelX(centerCol, centerRow);
        this.cameraY = hexGeometry.getPixelY(centerCol, centerRow);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        GameRenderer.applyHighQualityRendering(g2d);
        AffineTransform originalTransform = g2d.getTransform();

        double zoom = cameraManager.getZoomLevel();
        g2d.translate(getWidth() / 2.0, getHeight() / 2.0);
        g2d.scale(zoom, zoom);
        g2d.translate(-cameraX, -cameraY);

        Hex[][] grid = gameMap.getGrid();

        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                Hex hex = grid[row][col];
                if (hex == null) continue;

                Polygon hexPolygon = hexGeometry.getHexagonPolygon(col, row);
                boolean isDiscovered = true;

                if (isDiscovered) {
                    int x = (int) (hexGeometry.getPixelX(col, row) - hexGeometry.getWidth() / 2);
                    int y = (int) (hexGeometry.getPixelY(col, row) - hexGeometry.getHeight() / 2);

                    hexRenderer.render(g2d, hex, hexPolygon, x, y, hexGeometry.getWidth(), hexGeometry.getHeight());
                } else {
                    g2d.setColor(new Color(30, 30, 30));
                    g2d.fill(hexPolygon);
                }

                g2d.setColor(new Color(200, 200, 200, 100));
                g2d.setStroke(new BasicStroke(1));
                g2d.draw(hexPolygon);
            }
        }

        g2d.setTransform(originalTransform);
    }

    public void panCamera(double dx, double dy) {
        this.cameraX -= dx;
        this.cameraY -= dy;
        repaint();
    }
}
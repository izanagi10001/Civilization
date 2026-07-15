package view2;

import model.map.GameMap;
import model.map.Hex;
import javax.swing.*;
import java.awt.*;

public class GamePanel extends JPanel {

    private final GameMap gameMap;
    private final MapRenderer renderer;
    private double cameraX = 0;
    private double cameraY = 0;
    private double zoom = 1.0;

    public GamePanel(GameMap gameMap) {
        this.gameMap = gameMap;
        HexGeometry geometry = new HexGeometry(40.0);
        this.renderer = new MapRenderer(geometry);
        setBackground(new Color(30, 40, 50));

        // اضافه کردن هندلرِ ورودیِ جدید
        MapInputHandler inputHandler = new MapInputHandler(this);
        addMouseListener(inputHandler);
        addMouseMotionListener(inputHandler);
        addMouseWheelListener(inputHandler);
    }

    // متدهایی که MapInputHandler به آن‌ها نیاز دارد:
    public double getZoom() { return zoom; }

    public void panCamera(double dx, double dy) {
        this.cameraX += dx;
        this.cameraY += dy;
        repaint();
    }

    public void zoom(double factor) {
        this.zoom *= factor;
        this.zoom = Math.max(0.5, Math.min(zoom, 3.0)); // محدود کردن میزان زوم
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.scale(zoom, zoom);
        g2d.translate(cameraX, cameraY);

        Hex[][] grid = gameMap.getGrid();
        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                if (grid[row][col] != null) {
                    renderer.render(g2d, grid[row][col], col, row);
                }
            }
        }
    }
}
package view.map;

import model.map.GameMap;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Unit;
import view.assets.AssetManager;
import view.math.HexGeometry;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.HashMap;

public class GameMapPanel extends JPanel {

    private final GameMap gameMap;
    private final HexGeometry hexGeometry;
    private double cameraX;
    private double cameraY;
    private double zoom = 1.0;

    private Point lastMousePosition;
    private Hex selectedHex = null;
    private Map<Hex, Integer> reachableHexes = new HashMap<>();

    private Unit animatingUnit = null;
    private double animX, animY, stepX, stepY, targetX, targetY;
    private Timer animTimer;
    private Runnable onAnimComplete;

    private Unit draggedUnitVisual = null;
    private int dragMouseX = 0, dragMouseY = 0;

    public GameMapPanel(GameMap gameMap) {
        this.gameMap = gameMap;
        this.hexGeometry = new HexGeometry(85.0);
        setBackground(new Color(25, 35, 45));

        int centerRow = gameMap.getGrid().length / 2;
        int centerCol = gameMap.getGrid()[0].length / 2;
        this.cameraX = hexGeometry.getPixelX(centerCol, centerRow);
        this.cameraY = hexGeometry.getPixelY(centerCol, centerRow);

        MouseAdapter dragController = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) lastMousePosition = e.getPoint();
            }
            @Override
            public void mouseDragged(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e) && lastMousePosition != null) {
                    double dx = (e.getX() - lastMousePosition.x) / zoom;
                    double dy = (e.getY() - lastMousePosition.y) / zoom;
                    cameraX -= dx;
                    cameraY -= dy;
                    lastMousePosition = e.getPoint();
                    repaint();
                }
            }
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (e.getWheelRotation() < 0) zoom = Math.min(zoom * 1.15, 2.5);
                else zoom = Math.max(zoom / 1.15, 0.35);
                repaint();
            }
        };

        addMouseListener(dragController);
        addMouseMotionListener(dragController);
        addMouseWheelListener(dragController);
    }

    public void setSelection(Hex hex, Map<Hex, Integer> reachable) {
        this.selectedHex = hex;
        this.reachableHexes = reachable != null ? reachable : new HashMap<>();
        repaint();
    }

    public Hex getHexAtScreen(int mouseX, int mouseY) {
        double worldX = (mouseX - getWidth() / 2.0) / zoom + cameraX;
        double worldY = (mouseY - getHeight() / 2.0) / zoom + cameraY;

        for (int r = 0; r < gameMap.getGrid().length; r++) {
            for (int c = 0; c < gameMap.getGrid()[0].length; c++) {
                Hex hex = gameMap.getHex(r, c);
                if (hex != null && hexGeometry.getHexagonPolygon(c, r).contains(worldX, worldY)) return hex;
            }
        }
        return null;
    }

    public void setDragVisual(Unit u, int mx, int my) {
        this.draggedUnitVisual = u;
        this.dragMouseX = mx;
        this.dragMouseY = my;
        repaint();
    }

    public void animateMovement(Unit unit, Hex start, Hex end, Runnable onComplete) {
        this.animatingUnit = unit;
        this.onAnimComplete = onComplete;
        this.animX = hexGeometry.getPixelX(start.getCol(), start.getRow());
        this.animY = hexGeometry.getPixelY(start.getCol(), start.getRow());
        this.targetX = hexGeometry.getPixelX(end.getCol(), end.getRow());
        this.targetY = hexGeometry.getPixelY(end.getCol(), end.getRow());

        int frames = 15;
        this.stepX = (targetX - animX) / frames;
        this.stepY = (targetY - animY) / frames;

        if (animTimer != null && animTimer.isRunning()) animTimer.stop();
        animTimer = new Timer(15, e -> {
            animX += stepX;
            animY += stepY;
            if (Math.abs(targetX - animX) <= Math.abs(stepX) && Math.abs(targetY - animY) <= Math.abs(stepY)) {
                animatingUnit = null;
                animTimer.stop();
                if (onAnimComplete != null) onAnimComplete.run();
                repaint();
            } else {
                repaint();
            }
        });
        animTimer.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        AffineTransform originalTransform = g2d.getTransform();
        g2d.translate(getWidth() / 2.0, getHeight() / 2.0);
        g2d.scale(zoom, zoom);
        g2d.translate(-cameraX, -cameraY);

        Hex[][] grid = gameMap.getGrid();
        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                Hex hex = grid[row][col];
                if (hex == null) continue;

                Polygon poly = hexGeometry.getHexagonPolygon(col, row);
                int cx = (int) hexGeometry.getPixelX(col, row);
                int cy = (int) hexGeometry.getPixelY(col, row);
                int renderW = (int) (hexGeometry.getWidth() * 1.45);
                int renderH = (int) (hexGeometry.getHeight() * 1.45);
                int imgX = cx - (renderW / 2);
                int imgY = cy - (renderH / 2);

                BufferedImage tileImage = AssetManager.getAsset(hex.getTerrainType().name());
                Shape clip = g2d.getClip();
                g2d.clip(poly);
                Color baseColor = switch (hex.getTerrainType().name()) {
                    case "MOUNTAIN" -> new Color(110, 115, 120);
                    case "FOREST" -> new Color(30, 65, 30);
                    case "GRASSLAND" -> new Color(55, 120, 50);
                    default -> new Color(155, 140, 75);
                };
                g2d.setColor(baseColor);
                g2d.fillPolygon(poly);
                if (tileImage != null) g2d.drawImage(tileImage, imgX, imgY, renderW, renderH, null);
                g2d.setClip(clip);

                g2d.setColor(new Color(30, 25, 20, 160));
                g2d.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.drawPolygon(poly);

                if (hex.getResourceType() != null && hex.getResourceType() != ResourceType.NONE) {
                    BufferedImage resIcon = AssetManager.getAsset("ICON_" + hex.getResourceType().name());
                    if (resIcon != null) {
                        g2d.drawImage(resIcon, cx - 12, (int)(cy - (hexGeometry.getHeight() * 0.45)) + 4, 24, 24, null);
                    }
                }

                if (reachableHexes.containsKey(hex) && hex.getUnit() == null && draggedUnitVisual != null) {
                    g2d.setColor(new Color(150, 250, 200, 70));
                    g2d.fillPolygon(poly);
                }
                if (hex == selectedHex) {
                    g2d.setColor(new Color(255, 215, 50, 230));
                    g2d.setStroke(new BasicStroke(4.5f));
                    g2d.drawPolygon(poly);
                }
            }
        }

        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                Hex hex = grid[row][col];
                if (hex == null) continue;
                int cx = (int) hexGeometry.getPixelX(col, row);
                int cy = (int) hexGeometry.getPixelY(col, row);

                if (hex.getBuilding() != null) {
                    String buildKey = hex.getBuilding().getClass().getSimpleName().toUpperCase();
                    BufferedImage buildImg = AssetManager.getAsset(buildKey);
                    if (buildImg != null) {
                        if (buildKey.equals("TOWNHALL")) g2d.drawImage(buildImg, cx - 50, cy - 50, 100, 100, null);
                        else g2d.drawImage(buildImg, cx - 40, cy - 35, 80, 60, null);
                    } else if (!buildKey.equals("TOWNHALL")){
                        g2d.setColor(new Color(150, 80, 40));
                        g2d.fillRect(cx - 20, cy - 15, 40, 30);
                        g2d.setColor(Color.WHITE);
                        g2d.drawString(buildKey.substring(0,3), cx - 12, cy + 5);
                    }
                }

                if (hex.getUnit() != null && hex.getUnit() != animatingUnit && hex.getUnit() != draggedUnitVisual) {
                    g2d.setColor(new Color(50, 150, 255, 230));
                    g2d.fillOval(cx - 15, cy - 15, 30, 30);
                    g2d.setColor(Color.WHITE);
                    g2d.setFont(new Font("Arial", Font.BOLD, 14));
                    String init = hex.getUnit().getClass().getSimpleName().substring(0, 1);
                    FontMetrics fm = g2d.getFontMetrics();
                    g2d.drawString(init, cx - fm.stringWidth(init) / 2, cy + fm.getAscent() / 2 - 2);
                }
            }
        }

        if (animatingUnit != null) {
            g2d.setColor(new Color(250, 200, 50, 250));
            g2d.fillOval((int)animX - 16, (int)animY - 16, 32, 32);
            g2d.setColor(Color.BLACK);
            g2d.drawOval((int)animX - 16, (int)animY - 16, 32, 32);
        }
        g2d.setTransform(originalTransform);

        if (draggedUnitVisual != null) {
            g2d.setColor(new Color(150, 220, 255, 230));
            g2d.fillOval(dragMouseX - 18, dragMouseY - 18, 36, 36);
            g2d.setColor(Color.WHITE);
            g2d.drawOval(dragMouseX - 18, dragMouseY - 18, 36, 36);
        }
    }
}
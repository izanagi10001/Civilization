package view.map;

import controller.action.CameraManager;
import controller.action.SelectionManager;
import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;
import view.assets.AssetManager;
import view.math.HexGeometry;
import view.renderer.GameRenderer;
import view.renderer.HexRenderer;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.util.Map;

public class GameMapPanel extends JPanel {

    private final GameMap gameMap;
    private final HexGeometry hexGeometry;
    private final CameraManager cameraManager;
    private final SelectionManager selectionManager;
    private final HexRenderer hexRenderer;

    private double cameraX;
    private double cameraY;

    private Unit draggedUnit;
    private int dragMouseX;
    private int dragMouseY;
    private Map<Hex, Integer> currentReachableHexes;

    private Unit animatingUnit;
    private double animX, animY, targetX, targetY, stepX, stepY;
    private Timer animTimer;
    private Runnable onAnimComplete;

    public GameMapPanel(GameMap gameMap, CameraManager cameraManager, SelectionManager selectionManager) {
        this.gameMap = gameMap;
        this.cameraManager = cameraManager;
        this.selectionManager = selectionManager;
        this.hexGeometry = new HexGeometry(50.0);
        this.hexRenderer = new HexRenderer();
        setBackground(Color.BLACK);

        int centerRow = gameMap.getGrid().length / 2;
        int centerCol = gameMap.getGrid()[0].length / 2;
        this.cameraX = hexGeometry.getPixelX(centerCol, centerRow);
        this.cameraY = hexGeometry.getPixelY(centerCol, centerRow);
    }

    public GameMap getGameMap() {
        return gameMap;
    }

    public void setDraggingUnit(Unit unit, int startX, int startY, Map<Hex, Integer> reachable) {
        this.draggedUnit = unit;
        this.dragMouseX = startX;
        this.dragMouseY = startY;
        this.currentReachableHexes = reachable;
    }

    public void updateDragPosition(int x, int y) {
        this.dragMouseX = x;
        this.dragMouseY = y;
    }

    public void clearDrag() {
        this.draggedUnit = null;
        this.currentReachableHexes = null;
    }

    public void animateUnitMovement(Unit unit, Hex startHex, Hex endHex, Runnable onComplete) {
        this.animatingUnit = unit;
        this.onAnimComplete = onComplete;

        this.animX = hexGeometry.getPixelX(startHex.getCol(), startHex.getRow());
        this.animY = hexGeometry.getPixelY(startHex.getCol(), startHex.getRow());
        this.targetX = hexGeometry.getPixelX(endHex.getCol(), endHex.getRow());
        this.targetY = hexGeometry.getPixelY(endHex.getCol(), endHex.getRow());

        int frames = 15;
        this.stepX = (targetX - animX) / frames;
        this.stepY = (targetY - animY) / frames;

        if (animTimer != null && animTimer.isRunning()) animTimer.stop();

        animTimer = new Timer(16, e -> {
            animX += stepX;
            animY += stepY;

            if (Math.abs(animX - targetX) <= Math.abs(stepX) && Math.abs(animY - targetY) <= Math.abs(stepY)) {
                animTimer.stop();
                animatingUnit = null;
                if (onAnimComplete != null) onAnimComplete.run();
            }
            repaint();
        });
        animTimer.start();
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
                int x = (int) (hexGeometry.getPixelX(col, row) - hexGeometry.getWidth() / 2);
                int y = (int) (hexGeometry.getPixelY(col, row) - hexGeometry.getHeight() / 2);

                boolean isDiscovered = true;

                if (isDiscovered) {
                    boolean hideUnitHere = false;
                    if (hex.getUnit() != null) {
                        if (draggedUnit != null && hex.getUnit() == draggedUnit) hideUnitHere = true;
                        if (animatingUnit != null && hex.getUnit() == animatingUnit) hideUnitHere = true;
                    }

                    if (hideUnitHere) {
                        Unit temp = hex.getUnit();
                        hex.setUnit(null);
                        hexRenderer.render(g2d, hex, hexPolygon, x, y, hexGeometry.getWidth(), hexGeometry.getHeight());
                        hex.setUnit(temp);
                    } else {
                        hexRenderer.render(g2d, hex, hexPolygon, x, y, hexGeometry.getWidth(), hexGeometry.getHeight());
                    }
                } else {
                    g2d.setColor(new Color(20, 20, 25));
                    g2d.fill(hexPolygon);
                }

                g2d.setColor(new Color(40, 55, 30));
                g2d.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.draw(hexPolygon);

                if (selectionManager != null && hex == selectionManager.getSelectedHex()) {
                    g2d.setColor(new Color(255, 215, 0, 200));
                    g2d.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2d.draw(hexPolygon);
                }
            }
        }

        if (currentReachableHexes != null && !currentReachableHexes.isEmpty()) {
            Area reachableArea = new Area();
            for (Hex rHex : currentReachableHexes.keySet()) {
                Polygon poly = hexGeometry.getHexagonPolygon(rHex.getCol(), rHex.getRow());
                reachableArea.add(new Area(poly));
            }
            g2d.setColor(new Color(0, 200, 255, 30));
            g2d.fill(reachableArea);

            g2d.setColor(new Color(0, 255, 255, 200));
            g2d.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2d.draw(reachableArea);
        }

        if (animatingUnit != null) {
            String unitKey = animatingUnit.getClass().getSimpleName().toUpperCase();
            Image unitImg = AssetManager.getAsset(unitKey);
            if (unitImg != null) {
                int unitWidth = (int) (hexGeometry.getWidth() * 0.55);
                int unitHeight = (int) (hexGeometry.getHeight() * 0.55);
                int drawX = (int) animX - (unitWidth / 2);
                int drawY = (int) animY - unitHeight - 5;
                g2d.drawImage(unitImg, drawX, drawY, unitWidth, unitHeight, null);
            }
        }

        g2d.setTransform(originalTransform);

        if (draggedUnit != null) {
            String unitKey = draggedUnit.getClass().getSimpleName().toUpperCase();
            Image unitImg = AssetManager.getAsset(unitKey);
            if (unitImg != null) {
                int unitWidth = (int) (hexGeometry.getWidth() * zoom * 0.55);
                int unitHeight = (int) (hexGeometry.getHeight() * zoom * 0.55);
                g2d.drawImage(unitImg, dragMouseX - (unitWidth / 2), dragMouseY - unitHeight - 5, unitWidth, unitHeight, null);
            }
        }
    }

    public void panCamera(double dx, double dy) {
        this.cameraX -= dx;
        this.cameraY -= dy;
        repaint();
    }

    public Hex getHexAtScreen(int mouseX, int mouseY) {
        double zoom = cameraManager.getZoomLevel();
        double worldX = (mouseX - getWidth() / 2.0) / zoom + cameraX;
        double worldY = (mouseY - getHeight() / 2.0) / zoom + cameraY;

        Hex[][] grid = gameMap.getGrid();
        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                Hex hex = grid[row][col];
                if (hex == null) continue;
                Polygon polygon = hexGeometry.getHexagonPolygon(col, row);
                if (polygon.contains(worldX, worldY)) {
                    return hex;
                }
            }
        }
        return null;
    }
}
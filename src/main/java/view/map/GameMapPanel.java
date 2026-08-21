package view.map;
import model.map.GameMap;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Unit;
import model.buildings.Building;
import model.buildings.TownHall;
import model.game.GameState;
import model.entity.OwnerId;
import view.assets.AssetManager;
import view.math.HexGeometry;
import view.math.TerritoryBorderGeometry;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import model.climate.DisasterType;
import model.climate.Season;

public class GameMapPanel extends JPanel {
    private final GameMap gameMap;
    private final HexGeometry hexGeometry;
    private final Polygon[][] hexPolygons;
    private final TerritoryBorderGeometry territoryBorderGeometry;
    private final OwnerId playerId;
    private final GameState state;
    private double cameraX, cameraY;
    private double zoom = 1.0;
    private Point lastMousePosition;
    private Hex selectedHex = null;
    private Unit selectedUnit = null;
    private Map<Hex, Integer> reachableHexes = new HashMap<>();
    private Unit animatingUnit = null;
    private double animX, animY, stepX, stepY, targetX, targetY;
    private Timer animTimer;
    private final Timer weatherTimer;
    private Runnable onAnimComplete;
    private Unit draggedUnitVisual = null;
    private int dragMouseX = 0, dragMouseY = 0;
    private final MapEffectOverlay effectOverlay = new MapEffectOverlay();
    private String statusMessage;
    private boolean statusWarning;
    private long statusMessageExpiresAt;

    public GameMapPanel(GameMap gameMap) {
        this(gameMap, null, null);
    }

    public GameMapPanel(GameState state) {
        this(state.getGameMap(), state.getPlayerId(), state);
    }

    private GameMapPanel(GameMap gameMap, OwnerId playerId, GameState state) {
        this.gameMap = gameMap;
        this.playerId = playerId;
        this.state = state;
        this.hexGeometry = new HexGeometry(85.0);
        this.hexPolygons = createHexPolygons(gameMap, hexGeometry);
        this.territoryBorderGeometry = new TerritoryBorderGeometry();
        setBackground(new Color(25, 35, 45));
        int centerRow = gameMap.getGrid().length / 2, centerCol = gameMap.getGrid()[0].length / 2;
        this.cameraX = hexGeometry.getPixelX(centerCol, centerRow); this.cameraY = hexGeometry.getPixelY(centerCol, centerRow);

        MouseAdapter dragController = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { if (SwingUtilities.isRightMouseButton(e)) lastMousePosition = e.getPoint(); }
            @Override public void mouseDragged(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e) && lastMousePosition != null) {
                    cameraX -= (e.getX() - lastMousePosition.x) / zoom; cameraY -= (e.getY() - lastMousePosition.y) / zoom; lastMousePosition = e.getPoint(); repaint();
                }
            }
            @Override public void mouseWheelMoved(MouseWheelEvent e) { zoom = e.getWheelRotation() < 0 ? Math.min(zoom * 1.15, 2.5) : Math.max(zoom / 1.15, 0.35); repaint(); }
        };
        addMouseListener(dragController); addMouseMotionListener(dragController); addMouseWheelListener(dragController);
        setToolTipText("");
        weatherTimer = new Timer(80, event -> repaint());
        weatherTimer.start();
    }
    public void setSelection(Hex hex, Unit unit, Map<Hex, Integer> reachable) { this.selectedHex = hex; this.selectedUnit = unit; this.reachableHexes = reachable != null ? reachable : new HashMap<>(); repaint(); }
    public Hex getHexAtScreen(int mx, int my) {
        double wX = (mx - getWidth() / 2.0) / zoom + cameraX, wY = (my - getHeight() / 2.0) / zoom + cameraY;
        for (int r = 0; r < gameMap.getGrid().length; r++) for (int c = 0; c < gameMap.getGrid()[0].length; c++) {
            Hex hex = gameMap.getHex(r, c);
            if (hex != null && hexPolygons[r][c].contains(wX, wY)) return hex;
        } return null;
    }
    public void setDragVisual(Unit u, int mx, int my) { this.draggedUnitVisual = u; this.dragMouseX = mx; this.dragMouseY = my; repaint(); }
    public void showEffect(Hex hex, MapEffectType type, String label) {
        effectOverlay.add(hex, type, label);
        repaint();
    }
    public void showStatusMessage(String message, boolean warning) {
        if (message == null || message.isBlank()) return;
        statusMessage = message;
        statusWarning = warning;
        statusMessageExpiresAt = System.currentTimeMillis() + 2_800L;
        repaint();
    }
    public void animateMovement(Unit u, Hex st, Hex en, Runnable oc) {
        this.animatingUnit = u; this.onAnimComplete = oc;
        this.animX = hexGeometry.getPixelX(st.getCol(), st.getRow()); this.animY = hexGeometry.getPixelY(st.getCol(), st.getRow());
        this.targetX = hexGeometry.getPixelX(en.getCol(), en.getRow()); this.targetY = hexGeometry.getPixelY(en.getCol(), en.getRow());
        int f = 15; this.stepX = (targetX - animX) / f; this.stepY = (targetY - animY) / f;
        if (animTimer != null && animTimer.isRunning()) animTimer.stop();
        animTimer = new Timer(15, e -> {
            animX += stepX; animY += stepY;
            if (Math.abs(targetX - animX) <= Math.abs(stepX) && Math.abs(targetY - animY) <= Math.abs(stepY)) { animatingUnit = null; animTimer.stop(); if (onAnimComplete != null) onAnimComplete.run(); repaint(); } else repaint();
        }); animTimer.start();
    }

    public boolean isAnimating() {
        return animTimer != null && animTimer.isRunning();
    }
    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g); Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        AffineTransform ot = g2d.getTransform(); g2d.translate(getWidth() / 2.0, getHeight() / 2.0); g2d.scale(zoom, zoom); g2d.translate(-cameraX, -cameraY);

        Hex[][] grid = gameMap.getGrid();
        Rectangle2D visibleWorldBounds = getVisibleWorldBounds();
        for (int row = 0; row < grid.length; row++) for (int col = 0; col < grid[row].length; col++) {
            Hex hex = grid[row][col]; if (hex == null) continue;
            Polygon poly = hexPolygons[row][col];
            if (!visibleWorldBounds.intersects(poly.getBounds2D())) continue;
            if (!hex.isDiscovered()) {
                g2d.setColor(new Color(15, 18, 22)); g2d.fillPolygon(poly);
                g2d.setColor(new Color(25, 28, 35)); g2d.setStroke(new BasicStroke(1.5f)); g2d.drawPolygon(poly);
                if (reachableHexes.containsKey(hex) && canShowMovementTarget(hex)) {
                    g2d.setColor(new Color(150, 250, 200, 70)); g2d.fillPolygon(poly);
                }
                continue;
            }
            int cx = (int) hexGeometry.getPixelX(col, row), cy = (int) hexGeometry.getPixelY(col, row);
            int rW = (int) (hexGeometry.getWidth() * 1.45), rH = (int) (hexGeometry.getHeight() * 1.45);
            Shape clip = g2d.getClip(); g2d.clip(poly);
            Color bC = switch (hex.getTerrainType().name()) { case "MOUNTAIN" -> new Color(110, 115, 120); case "MOUNTAIN_RANGE" -> new Color(65, 70, 78); case "FOREST" -> new Color(30, 65, 30); case "GRASSLAND" -> new Color(55, 120, 50); case "COAST" -> new Color(210, 185, 105); case "SEA" -> new Color(30, 105, 165); default -> new Color(155, 140, 75); };
            g2d.setColor(bC); g2d.fillPolygon(poly);
            BufferedImage tileImage = AssetManager.getAsset(hex.getTerrainType().name()); if (tileImage != null) g2d.drawImage(tileImage, cx - (rW/2), cy - (rH/2), rW, rH, null);
            if (hex.isInsideBorder()) { g2d.setColor(new Color(15, 210, 250, 45)); g2d.fillPolygon(poly); } g2d.setClip(clip);
            g2d.setColor(new Color(30, 25, 20, 160)); g2d.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2d.drawPolygon(poly);
            if (hex.getResourceType() != null && hex.getResourceType() != ResourceType.NONE) { BufferedImage resIcon = AssetManager.getAsset("ICON_" + hex.getResourceType().name()); if (resIcon != null) g2d.drawImage(resIcon, cx - 12, (int)(cy - (hexGeometry.getHeight() * 0.45)) + 4, 24, 24, null); }
            if (reachableHexes.containsKey(hex) && canShowMovementTarget(hex)) { g2d.setColor(new Color(150, 250, 200, 70)); g2d.fillPolygon(poly); }
            if (hex == selectedHex) {
                int selectionAlpha = 170 + (int) (Math.abs(System.currentTimeMillis() / 80L % 10 - 5) * 14);
                g2d.setColor(new Color(255, 215, 50, Math.min(245, selectionAlpha)));
                g2d.setStroke(new BasicStroke(4.0f + (selectionAlpha - 170) / 70f));
                g2d.drawPolygon(poly);
            }
        }

        drawTerritoryBorder(g2d);
        drawInfrastructure(g2d);

        for (int row = 0; row < grid.length; row++) for (int col = 0; col < grid[row].length; col++) {
            Hex hex = grid[row][col]; if (hex == null || !hex.isDiscovered()) continue;
            if (!visibleWorldBounds.intersects(hexPolygons[row][col].getBounds2D())) continue;
            int cx = (int) hexGeometry.getPixelX(col, row), cy = (int) hexGeometry.getPixelY(col, row);
            if (hex.getBuilding() != null) {
                Building building = hex.getBuilding();
                String bK = building.getClass().getSimpleName().toUpperCase();
                BufferedImage bImg = AssetManager.getAsset(bK);
                if (bImg != null) { if (bK.equals("TOWNHALL")) g2d.drawImage(bImg, cx - 50, cy - 50, 100, 100, null); else g2d.drawImage(bImg, cx - 40, cy - 35, 80, 60, null);
                } else if (!bK.equals("TOWNHALL")) { g2d.setColor(new Color(150, 80, 40)); g2d.fillRect(cx - 20, cy - 15, 40, 30); g2d.setColor(Color.WHITE); g2d.drawString(bK.substring(0,3), cx - 12, cy + 5); }
                drawBuildingHealth(g2d, building, cx, cy);
            }
            drawUnitStack(g2d, hex, cx, cy);
        }
        if (animatingUnit != null) { g2d.setColor(new Color(250, 200, 50, 250)); g2d.fillOval((int)animX - 16, (int)animY - 16, 32, 32); g2d.setColor(Color.BLACK); g2d.setStroke(new BasicStroke(2)); g2d.drawOval((int)animX - 16, (int)animY - 16, 32, 32); }
        drawDisasterEffect(g2d);
        effectOverlay.paint(g2d, hexGeometry);
        g2d.setTransform(ot);
        drawSeasonEffect(g2d);
        if (draggedUnitVisual != null) { g2d.setColor(new Color(150, 220, 255, 230)); g2d.fillOval(dragMouseX - 18, dragMouseY - 18, 36, 36); g2d.setColor(Color.WHITE); g2d.drawOval(dragMouseX - 18, dragMouseY - 18, 36, 36); }
        drawStatusMessage(g2d);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!weatherTimer.isRunning()) weatherTimer.start();
    }

    @Override
    public void removeNotify() {
        weatherTimer.stop();
        super.removeNotify();
    }

    private void drawDisasterEffect(Graphics2D graphics) {
        if (state == null) return;
        state.getClimateState().getLatestDisaster()
                .filter(event -> event.visibleToPlayer() && event.turn() >= state.getCurrentTurn() - 1)
                .ifPresent(event -> {
                    long frame = System.currentTimeMillis() / 80L;
                    for (model.climate.MapPosition position : event.affectedPositions()) {
                        Hex hex = gameMap.getHex(position.row(), position.column());
                        if (hex == null || !hex.isDiscovered()) continue;
                        Polygon polygon = hexPolygons[position.row()][position.column()];
                        int centerX = (int) hexGeometry.getPixelX(position.column(), position.row());
                        int centerY = (int) hexGeometry.getPixelY(position.column(), position.row());
                        if (event.type() == DisasterType.FLOOD) {
                            int alpha = 80 + (int) (Math.abs(frame % 10 - 5) * 8);
                            graphics.setColor(new Color(30, 145, 235, alpha));
                            graphics.fillPolygon(polygon);
                            graphics.setColor(new Color(185, 235, 255, 210));
                            graphics.drawArc(centerX - 28, centerY - 10, 56, 20, 0, 180);
                        } else if (event.type() == DisasterType.EARTHQUAKE) {
                            int shake = (int) (frame % 3) - 1;
                            graphics.setColor(new Color(65, 35, 20, 230));
                            graphics.setStroke(new BasicStroke(3f));
                            graphics.drawLine(centerX - 25 + shake, centerY - 18,
                                    centerX - 5 + shake, centerY + 2);
                            graphics.drawLine(centerX - 5 + shake, centerY + 2,
                                    centerX + 18 + shake, centerY + 24);
                        } else if (event.type() == DisasterType.BEAR_ATTACK) {
                            int alpha = 55 + (int) (Math.abs(frame % 10 - 5) * 14);
                            graphics.setColor(new Color(230, 85, 45, alpha));
                            graphics.fillPolygon(polygon);
                            if (position.equals(event.center())) {
                                graphics.setColor(new Color(255, 210, 145, 235));
                                graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND,
                                        BasicStroke.JOIN_ROUND));
                                for (int slash = -1; slash <= 1; slash++) {
                                    int offset = slash * 9;
                                    graphics.drawLine(centerX - 22 + offset, centerY - 25,
                                            centerX + 10 + offset, centerY + 22);
                                }
                            }
                        }
                    }
                });
    }

    private void drawSeasonEffect(Graphics2D graphics) {
        if (state == null) return;
        Season season = state.getClimateState().getSeason();
        long frame = System.currentTimeMillis() / 80L;
        if (season == Season.SUMMER) {
            graphics.setColor(new Color(255, 185, 55, 22));
            graphics.fillRect(0, 0, getWidth(), getHeight());
            return;
        }
        int particleCount = Math.max(35, getWidth() / 25);
        for (int index = 0; index < particleCount; index++) {
            int x = Math.floorMod(index * 97 + (int) (frame * (season == Season.AUTUMN ? 9 : 2)),
                    Math.max(1, getWidth()));
            int y = Math.floorMod(index * 53 + (int) (frame * (season == Season.WINTER ? 5 : 3)),
                    Math.max(1, getHeight()));
            if (season == Season.WINTER) {
                graphics.setColor(new Color(245, 250, 255, 190));
                graphics.fillOval(x, y, 5, 5);
            } else if (season == Season.AUTUMN) {
                graphics.setColor(new Color(155, 205, 245, 150));
                graphics.drawLine(x, y, x - 7, y + 16);
            } else {
                graphics.setColor(new Color(255, 175, 205, 135));
                graphics.fillOval(x, y, 4, 3);
            }
        }
    }

    private boolean canShowMovementTarget(Hex hex) {
        return draggedUnitVisual != null && hex.canAcceptUnit(draggedUnitVisual);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        Hex hex = getHexAtScreen(event.getX(), event.getY());
        if (hex == null || !hex.isDiscovered()) return null;
        String resource = hex.getResourceType() == null || hex.getResourceType() == ResourceType.NONE
                ? "None" : hex.getResourceType() + " (" + (int) hex.getResourceCapacity() + ")";
        String building = hex.getBuilding() == null ? "None" : hex.getBuilding().getClass().getSimpleName();
        return "<html><b>" + hex.getTerrainType().getDisplayName() + "</b><br>"
                + hex.getTerrainType().getTraversalDescription() + "<br>Resource: " + resource
                + "<br>Territory: " + (hex.isInsideBorder() ? "Yours" : "Unclaimed")
                + "<br>Building: " + building + "<br>Road: " + (hex.hasRoad() ? "Yes" : "No") + "</html>";
    }

    private void drawTerritoryBorder(Graphics2D graphics) {
        List<Line2D.Double> boundary = territoryBorderGeometry.calculate(gameMap, hexPolygons);
        Stroke previousStroke = graphics.getStroke();
        graphics.setColor(new Color(0, 35, 55, 210));
        graphics.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        boundary.forEach(graphics::draw);
        graphics.setColor(new Color(20, 225, 255, 245));
        graphics.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        boundary.forEach(graphics::draw);
        graphics.setStroke(previousStroke);
    }

    private void drawInfrastructure(Graphics2D graphics) {
        Stroke previousStroke = graphics.getStroke();
        for (model.map.HexEdge edge : gameMap.getEdges()) {
            if (!edge.getFirstHex().isDiscovered() || !edge.getSecondHex().isDiscovered()) continue;
            int firstX = (int) hexGeometry.getPixelX(edge.getFirstHex().getCol(), edge.getFirstHex().getRow());
            int firstY = (int) hexGeometry.getPixelY(edge.getFirstHex().getCol(), edge.getFirstHex().getRow());
            int secondX = (int) hexGeometry.getPixelX(edge.getSecondHex().getCol(), edge.getSecondHex().getRow());
            int secondY = (int) hexGeometry.getPixelY(edge.getSecondHex().getCol(), edge.getSecondHex().getRow());
            if (edge.hasRiver()) {
                graphics.setColor(new Color(35, 155, 230, 220));
                graphics.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                drawEdgeBoundary(graphics, firstX, firstY, secondX, secondY, 34);
            }
            if (edge.hasRoadConnection()) {
                graphics.setColor(new Color(175, 125, 65, 230));
                graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                graphics.drawLine(firstX, firstY, secondX, secondY);
            }
            if (edge.getWall().isPresent()) {
                graphics.setColor(new Color(205, 205, 215, 245));
                graphics.setStroke(new BasicStroke(6f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
                drawEdgeBoundary(graphics, firstX, firstY, secondX, secondY, 42);
            }
        }
        graphics.setStroke(previousStroke);
    }

    private void drawEdgeBoundary(Graphics2D graphics, int firstX, int firstY, int secondX, int secondY, int length) {
        double deltaX = secondX - firstX;
        double deltaY = secondY - firstY;
        double magnitude = Math.max(1.0, Math.hypot(deltaX, deltaY));
        double perpendicularX = -deltaY / magnitude * length / 2.0;
        double perpendicularY = deltaX / magnitude * length / 2.0;
        int middleX = (firstX + secondX) / 2;
        int middleY = (firstY + secondY) / 2;
        graphics.drawLine((int) (middleX - perpendicularX), (int) (middleY - perpendicularY),
                (int) (middleX + perpendicularX), (int) (middleY + perpendicularY));
    }

    private Rectangle2D getVisibleWorldBounds() {
        double worldWidth = getWidth() / zoom;
        double worldHeight = getHeight() / zoom;
        double padding = hexGeometry.getHeight();
        return new Rectangle2D.Double(
                cameraX - worldWidth / 2.0 - padding,
                cameraY - worldHeight / 2.0 - padding,
                worldWidth + padding * 2.0,
                worldHeight + padding * 2.0);
    }

    private static Polygon[][] createHexPolygons(GameMap gameMap, HexGeometry geometry) {
        Hex[][] grid = gameMap.getGrid();
        Polygon[][] polygons = new Polygon[grid.length][grid[0].length];
        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                if (grid[row][col] != null) polygons[row][col] = geometry.getHexagonPolygon(col, row);
            }
        }
        return polygons;
    }

    private void drawUnitStack(Graphics2D graphics, Hex hex, int centerX, int centerY) {
        List<Unit> visibleUnits = hex.getUnits().stream()
                .filter(unit -> unit != animatingUnit && unit != draggedUnitVisual)
                .toList();
        int renderedCount = Math.min(visibleUnits.size(), 3);
        for (int index = 0; index < renderedCount; index++) {
            Unit unit = visibleUnits.get(index);
            int offsetX = (int) Math.round((index - (renderedCount - 1) / 2.0) * 20.0);
            int offsetY = index * 4;
            int x = centerX + offsetX;
            int y = centerY + offsetY;
            graphics.setColor(playerId == null || unit.isOwnedBy(playerId)
                    ? new Color(50, 150, 255, 230)
                    : new Color(210, 95, 55, 230));
            graphics.fillOval(x - 14, y - 14, 28, 28);
            graphics.setColor(unit == selectedUnit ? new Color(255, 215, 50) : Color.WHITE);
            graphics.setStroke(new BasicStroke(unit == selectedUnit ? 3.0f : 1.5f));
            graphics.drawOval(x - 14, y - 14, 28, 28);
            graphics.setFont(new Font("Arial", Font.BOLD, 13));
            String initial = unit.getClass().getSimpleName().substring(0, 1);
            graphics.drawString(initial, x - graphics.getFontMetrics().stringWidth(initial) / 2,
                    y + graphics.getFontMetrics().getAscent() / 2 - 2);
            drawHealthBar(graphics, x - 14, y + 17, 28, 4,
                    unit.getHitPoints(), unit.getMaxHitPoints());
        }
        if (visibleUnits.size() > renderedCount) {
            String remaining = "+" + (visibleUnits.size() - renderedCount);
            graphics.setColor(new Color(25, 35, 50, 230));
            graphics.fillRoundRect(centerX + 18, centerY + 12, 28, 18, 8, 8);
            graphics.setColor(Color.WHITE);
            graphics.setFont(new Font("Arial", Font.BOLD, 11));
            graphics.drawString(remaining, centerX + 23, centerY + 25);
        }
    }

    private void drawBuildingHealth(Graphics2D graphics, Building building, int centerX, int centerY) {
        if (!(building instanceof TownHall) && building.getHitPoints() == building.getMaxHitPoints()) return;
        int y = centerY + (building instanceof TownHall ? 47 : 33);
        drawHealthBar(graphics, centerX - 34, y, 68, 7,
                building.getHitPoints(), building.getMaxHitPoints());
        if (building instanceof TownHall) {
            String health = "HP " + building.getHitPoints() + "/" + building.getMaxHitPoints();
            graphics.setFont(new Font("SansSerif", Font.BOLD, 10));
            int width = graphics.getFontMetrics().stringWidth(health);
            graphics.setColor(new Color(15, 20, 28, 220));
            graphics.fillRoundRect(centerX - width / 2 - 4, y + 9, width + 8, 15, 7, 7);
            graphics.setColor(Color.WHITE);
            graphics.drawString(health, centerX - width / 2, y + 20);
        }
    }

    private void drawHealthBar(Graphics2D graphics, int x, int y, int width, int height,
                               int hitPoints, int maxHitPoints) {
        double ratio = maxHitPoints <= 0 ? 0.0 : (double) hitPoints / maxHitPoints;
        int filledWidth = (int) Math.round(width * ratio);
        graphics.setColor(new Color(25, 28, 32, 230));
        graphics.fillRoundRect(x - 1, y - 1, width + 2, height + 2, height, height);
        Color healthColor = ratio > 0.6 ? new Color(75, 220, 100)
                : ratio > 0.3 ? new Color(245, 190, 55) : new Color(235, 70, 60);
        graphics.setColor(healthColor);
        graphics.fillRoundRect(x, y, filledWidth, height, height, height);
    }

    private void drawStatusMessage(Graphics2D graphics) {
        long remaining = statusMessageExpiresAt - System.currentTimeMillis();
        if (statusMessage == null || remaining <= 0) return;
        float opacity = remaining < 350 ? remaining / 350f : 1f;
        Composite previousComposite = graphics.getComposite();
        graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
        graphics.setFont(new Font("SansSerif", Font.BOLD, 15));
        int width = Math.min(getWidth() - 40, graphics.getFontMetrics().stringWidth(statusMessage) + 34);
        int x = (getWidth() - width) / 2;
        int y = getHeight() - 92;
        graphics.setColor(statusWarning ? new Color(125, 35, 30, 235) : new Color(25, 90, 65, 235));
        graphics.fillRoundRect(x, y, width, 42, 18, 18);
        graphics.setColor(statusWarning ? new Color(255, 205, 195) : new Color(205, 255, 220));
        String rendered = fitMessage(graphics, statusMessage, width - 24);
        int textWidth = graphics.getFontMetrics().stringWidth(rendered);
        graphics.drawString(rendered, (getWidth() - textWidth) / 2, y + 27);
        graphics.setComposite(previousComposite);
    }

    private String fitMessage(Graphics2D graphics, String message, int maxWidth) {
        if (graphics.getFontMetrics().stringWidth(message) <= maxWidth) return message;
        String shortened = message;
        while (shortened.length() > 4
                && graphics.getFontMetrics().stringWidth(shortened + "…") > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened.stripTrailing() + "…";
    }
}

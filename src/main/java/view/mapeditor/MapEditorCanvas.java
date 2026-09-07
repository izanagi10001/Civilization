package view.mapeditor;

import controller.mapeditor.MapEditorController;
import model.editor.MapDesign;
import model.editor.MapDesignEdge;
import model.map.TerrainType;
import model.resources.ResourceType;
import view.assets.AssetManager;
import view.math.HexGeometry;

import javax.swing.JPanel;
import javax.swing.ToolTipManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

final class MapEditorCanvas extends JPanel {
    enum Tool { TERRAIN, RESOURCE, RIVER, WALL }

    private final MapEditorController controller;
    private final Consumer<String> status;
    private final HexGeometry geometry = new HexGeometry(29.0);
    private Polygon[][] polygons;
    private Tool tool = Tool.TERRAIN;
    private TerrainType selectedTerrain = TerrainType.PLAINS;
    private ResourceType selectedResource = ResourceType.NONE;
    private int edgeStartRow = -1;
    private int edgeStartColumn = -1;

    MapEditorCanvas(MapEditorController controller, Consumer<String> status) {
        this.controller = controller;
        this.status = status;
        setBackground(new Color(18, 25, 33));
        ToolTipManager.sharedInstance().registerComponent(this);
        rebuild();
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                int[] coordinate = coordinateAt(event.getX(), event.getY());
                if (coordinate != null) applyTool(coordinate[0], coordinate[1]);
            }
        });
    }

    void rebuild() {
        MapDesign design = controller.getDesign();
        polygons = new Polygon[design.height()][design.width()];
        int maximumX = 0;
        int maximumY = 0;
        for (int row = 0; row < design.height(); row++) {
            for (int column = 0; column < design.width(); column++) {
                Polygon polygon = translatedPolygon(column, row);
                polygons[row][column] = polygon;
                maximumX = Math.max(maximumX, polygon.getBounds().x + polygon.getBounds().width);
                maximumY = Math.max(maximumY, polygon.getBounds().y + polygon.getBounds().height);
            }
        }
        setPreferredSize(new Dimension(maximumX + 36, maximumY + 36));
        revalidate();
        repaint();
    }

    void selectTerrain(TerrainType terrain) {
        tool = Tool.TERRAIN;
        selectedTerrain = terrain;
        clearEdgeSelection();
    }

    void selectResource(ResourceType resource) {
        tool = Tool.RESOURCE;
        selectedResource = resource;
        clearEdgeSelection();
    }

    void selectEdgeTool(Tool tool) {
        if (tool != Tool.RIVER && tool != Tool.WALL) throw new IllegalArgumentException("Edge tool");
        this.tool = tool;
        clearEdgeSelection();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D drawing = (Graphics2D) graphics.create();
        try {
            drawing.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            drawing.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            paintHexes(drawing);
            paintEdges(drawing);
            paintCenter(drawing);
            paintEdgeSelection(drawing);
        } finally {
            drawing.dispose();
        }
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int[] coordinate = coordinateAt(event.getX(), event.getY());
        if (coordinate == null) return null;
        MapDesign design = controller.getDesign();
        ResourceType resource = design.getResource(coordinate[0], coordinate[1]);
        return "<html>Row " + coordinate[0] + ", Column " + coordinate[1] + "<br>"
                + design.getTerrain(coordinate[0], coordinate[1]).getDisplayName()
                + "<br>Resource: " + (resource == null ? "None" : resource) + "</html>";
    }

    private void paintHexes(Graphics2D drawing) {
        MapDesign design = controller.getDesign();
        for (int row = 0; row < design.height(); row++) {
            for (int column = 0; column < design.width(); column++) {
                Polygon polygon = polygons[row][column];
                TerrainType terrain = design.getTerrain(row, column);
                drawing.setColor(color(terrain));
                drawing.fillPolygon(polygon);
                BufferedImage image = AssetManager.getAsset(terrain.name());
                if (image != null) {
                    var bounds = polygon.getBounds();
                    var oldClip = drawing.getClip();
                    drawing.clip(polygon);
                    drawing.drawImage(image, bounds.x, bounds.y, bounds.width, bounds.height, null);
                    drawing.setClip(oldClip);
                }
                if (terrain == TerrainType.VOLCANO) {
                    int x = centerX(column, row);
                    int y = centerY(column, row);
                    drawing.setColor(new Color(255, 82, 28, 235));
                    drawing.fillPolygon(new Polygon(new int[]{x - 15, x, x + 15},
                            new int[]{y + 14, y - 17, y + 14}, 3));
                    drawing.setColor(new Color(255, 205, 65, 240));
                    drawing.fillOval(x - 6, y - 11, 12, 6);
                }
                drawing.setColor(new Color(20, 26, 31, 185));
                drawing.setStroke(new BasicStroke(1.3f));
                drawing.drawPolygon(polygon);
                ResourceType resource = design.getResource(row, column);
                if (resource != null && resource != ResourceType.NONE) {
                    int x = centerX(column, row);
                    int y = centerY(column, row);
                    drawing.setColor(new Color(20, 25, 30, 225));
                    drawing.fillOval(x - 11, y - 11, 22, 22);
                    drawing.setColor(new Color(255, 226, 135));
                    drawing.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                    String label = resource.name().substring(0, 1);
                    drawing.drawString(label, x - drawing.getFontMetrics().stringWidth(label) / 2, y + 4);
                }
            }
        }
    }

    private void paintEdges(Graphics2D drawing) {
        MapDesign design = controller.getDesign();
        drawing.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        drawing.setColor(new Color(35, 160, 245, 225));
        for (MapDesignEdge edge : design.rivers()) drawConnection(drawing, edge);
        drawing.setStroke(new BasicStroke(4f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        drawing.setColor(new Color(240, 198, 90, 245));
        for (MapDesignEdge edge : design.walls()) drawConnection(drawing, edge);
    }

    private void paintCenter(Graphics2D drawing) {
        MapDesign design = controller.getDesign();
        int row = design.height() / 2;
        int column = design.width() / 2;
        Polygon polygon = polygons[row][column];
        drawing.setColor(new Color(255, 225, 95));
        drawing.setStroke(new BasicStroke(3f));
        drawing.drawPolygon(polygon);
        drawing.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9));
        drawing.drawString("START", centerX(column, row) - 15, centerY(column, row) + 4);
    }

    private void paintEdgeSelection(Graphics2D drawing) {
        if (edgeStartRow < 0) return;
        drawing.setColor(new Color(255, 245, 145));
        drawing.setStroke(new BasicStroke(4f));
        drawing.drawPolygon(polygons[edgeStartRow][edgeStartColumn]);
    }

    private void applyTool(int row, int column) {
        try {
            switch (tool) {
                case TERRAIN -> controller.paintTerrain(row, column, selectedTerrain);
                case RESOURCE -> controller.paintResource(row, column, selectedResource);
                case RIVER, WALL -> applyEdge(row, column);
            }
            repaint();
        } catch (IllegalArgumentException exception) {
            status.accept(exception.getMessage());
        }
    }

    private void applyEdge(int row, int column) {
        if (edgeStartRow < 0) {
            edgeStartRow = row;
            edgeStartColumn = column;
            status.accept("Select an adjacent hex to toggle the " + tool.name().toLowerCase() + ".");
            return;
        }
        if (tool == Tool.RIVER) controller.toggleRiver(edgeStartRow, edgeStartColumn, row, column);
        else controller.toggleWall(edgeStartRow, edgeStartColumn, row, column);
        clearEdgeSelection();
        status.accept(tool == Tool.RIVER ? "River edge updated." : "Wall edge updated.");
    }

    private int[] coordinateAt(int x, int y) {
        MapDesign design = controller.getDesign();
        for (int row = 0; row < design.height(); row++) {
            for (int column = 0; column < design.width(); column++) {
                if (polygons[row][column].contains(x, y)) return new int[]{row, column};
            }
        }
        return null;
    }

    private void drawConnection(Graphics2D drawing, MapDesignEdge edge) {
        drawing.drawLine(centerX(edge.firstColumn(), edge.firstRow()), centerY(edge.firstColumn(), edge.firstRow()),
                centerX(edge.secondColumn(), edge.secondRow()), centerY(edge.secondColumn(), edge.secondRow()));
    }

    private Polygon translatedPolygon(int column, int row) {
        Polygon source = geometry.getHexagonPolygon(column, row);
        Polygon translated = new Polygon();
        for (int index = 0; index < source.npoints; index++) {
            translated.addPoint(source.xpoints[index] + 48, source.ypoints[index] + 48);
        }
        return translated;
    }

    private int centerX(int column, int row) { return (int) geometry.getPixelX(column, row) + 48; }
    private int centerY(int column, int row) { return (int) geometry.getPixelY(column, row) + 48; }
    private void clearEdgeSelection() { edgeStartRow = -1; edgeStartColumn = -1; repaint(); }

    private Color color(TerrainType terrain) {
        return switch (terrain) {
            case PLAINS -> new Color(170, 145, 78);
            case FOREST -> new Color(36, 91, 48);
            case MOUNTAIN -> new Color(125, 130, 135);
            case MOUNTAIN_RANGE -> new Color(69, 73, 82);
            case VOLCANO -> new Color(89, 46, 39);
            case GRASSLAND -> new Color(78, 142, 65);
            case COAST -> new Color(214, 189, 112);
            case SEA -> new Color(35, 111, 174);
        };
    }
}

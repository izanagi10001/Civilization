package view.math;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;

import java.awt.Polygon;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TerritoryBorderGeometry {
    public List<Line2D.Double> calculate(GameMap gameMap, Polygon[][] polygons) {
        Objects.requireNonNull(gameMap, "gameMap");
        Objects.requireNonNull(polygons, "polygons");
        List<Line2D.Double> boundary = new ArrayList<>();
        for (Hex hex : gameMap.getAllHexes()) {
            if (hex == null || !hex.isInsideBorder()) continue;
            Polygon polygon = polygonAt(polygons, hex);
            boolean[] internalSides = new boolean[polygon.npoints];
            for (Hex neighbor : HexUtils.getNeighbors(hex.getRow(), hex.getCol(), gameMap.getGrid())) {
                if (!neighbor.isInsideBorder()) continue;
                internalSides[sideFacing(polygon, polygonAt(polygons, neighbor))] = true;
            }
            for (int side = 0; side < polygon.npoints; side++) {
                if (internalSides[side]) continue;
                int next = (side + 1) % polygon.npoints;
                boundary.add(new Line2D.Double(
                        polygon.xpoints[side],
                        polygon.ypoints[side],
                        polygon.xpoints[next],
                        polygon.ypoints[next]
                ));
            }
        }
        return List.copyOf(boundary);
    }

    private Polygon polygonAt(Polygon[][] polygons, Hex hex) {
        if (hex.getRow() < 0 || hex.getRow() >= polygons.length
                || polygons[hex.getRow()] == null
                || hex.getCol() < 0 || hex.getCol() >= polygons[hex.getRow()].length
                || polygons[hex.getRow()][hex.getCol()] == null) {
            throw new IllegalArgumentException("Missing polygon for map hex");
        }
        return polygons[hex.getRow()][hex.getCol()];
    }

    private int sideFacing(Polygon source, Polygon neighbor) {
        double sourceCenterX = centerX(source);
        double sourceCenterY = centerY(source);
        double directionX = centerX(neighbor) - sourceCenterX;
        double directionY = centerY(neighbor) - sourceCenterY;
        int bestSide = 0;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int side = 0; side < source.npoints; side++) {
            int next = (side + 1) % source.npoints;
            double midpointX = (source.xpoints[side] + source.xpoints[next]) / 2.0;
            double midpointY = (source.ypoints[side] + source.ypoints[next]) / 2.0;
            double score = (midpointX - sourceCenterX) * directionX
                    + (midpointY - sourceCenterY) * directionY;
            if (score > bestScore) {
                bestScore = score;
                bestSide = side;
            }
        }
        return bestSide;
    }

    private double centerX(Polygon polygon) {
        double sum = 0;
        for (int index = 0; index < polygon.npoints; index++) sum += polygon.xpoints[index];
        return sum / polygon.npoints;
    }

    private double centerY(Polygon polygon) {
        double sum = 0;
        for (int index = 0; index < polygon.npoints; index++) sum += polygon.ypoints[index];
        return sum / polygon.npoints;
    }
}

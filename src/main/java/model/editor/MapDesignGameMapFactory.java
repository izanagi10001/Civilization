package model.editor;

import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.map.Wall;

import java.util.Objects;

public final class MapDesignGameMapFactory {
    public GameMap create(MapDesign design, OwnerId playerId) {
        Objects.requireNonNull(design, "design");
        Objects.requireNonNull(playerId, "playerId");
        Hex[][] grid = new Hex[design.height()][design.width()];
        for (int row = 0; row < design.height(); row++) {
            for (int column = 0; column < design.width(); column++) {
                var resource = design.getResource(row, column);
                grid[row][column] = new Hex(row, column,
                        resource == null ? 0.0 : MapDesign.DEFAULT_RESOURCE_CAPACITY,
                        design.getTerrain(row, column), resource);
            }
        }
        GameMap map = new GameMap(grid);
        for (MapDesignEdge edge : design.rivers()) {
            map.getEdge(map.getHex(edge.firstRow(), edge.firstColumn()),
                    map.getHex(edge.secondRow(), edge.secondColumn()))
                    .ifPresent(hexEdge -> hexEdge.setRiver(true));
        }
        for (MapDesignEdge edge : design.walls()) {
            Hex protectedHex = map.getHex(edge.firstRow(), edge.firstColumn());
            map.getEdge(protectedHex, map.getHex(edge.secondRow(), edge.secondColumn()))
                    .ifPresent(hexEdge -> hexEdge.placeWall(new Wall(playerId), protectedHex));
        }
        return map;
    }
}

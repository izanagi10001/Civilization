package model.editor;

import java.io.Serial;
import java.io.Serializable;

public record MapDesignEdge(int firstRow, int firstColumn,
                            int secondRow, int secondColumn) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public MapDesignEdge {
        if (firstRow < 0 || firstColumn < 0 || secondRow < 0 || secondColumn < 0) {
            throw new IllegalArgumentException("Negative map edge coordinate");
        }
        if (!areAdjacent(firstRow, firstColumn, secondRow, secondColumn)) {
            throw new IllegalArgumentException("Map edge hexes must be adjacent");
        }
        if (compare(firstRow, firstColumn, secondRow, secondColumn) > 0) {
            int row = firstRow;
            int column = firstColumn;
            firstRow = secondRow;
            firstColumn = secondColumn;
            secondRow = row;
            secondColumn = column;
        }
    }

    public static MapDesignEdge between(int firstRow, int firstColumn, int secondRow, int secondColumn) {
        return new MapDesignEdge(firstRow, firstColumn, secondRow, secondColumn);
    }

    private static boolean areAdjacent(int firstRow, int firstColumn, int secondRow, int secondColumn) {
        int[][] offsets = firstRow % 2 == 0
                ? new int[][]{{-1, -1}, {-1, 0}, {0, -1}, {0, 1}, {1, -1}, {1, 0}}
                : new int[][]{{-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, 0}, {1, 1}};
        for (int[] offset : offsets) {
            if (firstRow + offset[0] == secondRow && firstColumn + offset[1] == secondColumn) return true;
        }
        return false;
    }

    private static int compare(int firstRow, int firstColumn, int secondRow, int secondColumn) {
        int row = Integer.compare(firstRow, secondRow);
        return row != 0 ? row : Integer.compare(firstColumn, secondColumn);
    }
}

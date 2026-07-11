package model;

import model.generator.MapGenerator;
import model.map.Hex;
import model.map.TerrainType;

public class Main {
    public static void main(String[] args) {
        MapGenerator mapGenerator = new MapGenerator();
        Hex[][] map = mapGenerator.generateMap();

        int centerRow = MapGenerator.MAP_HEIGHT / 2;
        int centerCol = MapGenerator.MAP_WIDTH / 2;

        for (int row = 0; row < MapGenerator.MAP_HEIGHT; row++) {
            if (row % 2 != 0) {
                System.out.print(" ");
            }

            for (int col = 0; col < MapGenerator.MAP_WIDTH; col++) {
                TerrainType type = map[row][col].getTerrainType();

                if (row == centerRow && col == centerCol) {
                    System.out.print("H ");
                } else if (type == TerrainType.MOUNTAIN) {
                    System.out.print("M ");
                } else if (type == TerrainType.FOREST) {
                    System.out.print("F ");
                } else {
                    System.out.print(". ");
                }
            }
            System.out.println();
        }
    }
}
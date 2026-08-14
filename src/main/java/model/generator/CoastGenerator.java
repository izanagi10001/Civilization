package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

public final class CoastGenerator implements TerrainPopulator {
    @Override
    public void populate(Hex[][] map) {
        for (Hex[] row : map) {
            for (Hex hex : row) {
                if (hex.getTerrainType() != TerrainType.PLAINS
                        && hex.getTerrainType() != TerrainType.GRASSLAND) continue;
                boolean besideSea = HexUtils.getNeighbors(hex.getRow(), hex.getCol(), map).stream()
                        .anyMatch(neighbor -> neighbor.getTerrainType() == TerrainType.SEA);
                if (besideSea) hex.setTerrainType(TerrainType.COAST);
            }
        }
    }
}

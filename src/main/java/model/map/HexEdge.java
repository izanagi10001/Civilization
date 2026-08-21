package model.map;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;

public final class HexEdge implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int RIVER_CROSSING_COST = 1;
    public static final int ROAD_MOVEMENT_COST = 1;

    private final Hex firstHex;
    private final Hex secondHex;
    private boolean river;
    private Wall wall;

    HexEdge(Hex firstHex, Hex secondHex) {
        Hex first = Objects.requireNonNull(firstHex, "firstHex");
        Hex second = Objects.requireNonNull(secondHex, "secondHex");
        if (first == second) throw new IllegalArgumentException("An edge requires two distinct hexes");
        if (compareCoordinates(first, second) <= 0) {
            this.firstHex = first;
            this.secondHex = second;
        } else {
            this.firstHex = second;
            this.secondHex = first;
        }
    }

    public boolean contains(Hex hex) {
        return hex != null && (hex == firstHex || hex == secondHex);
    }

    public Hex getOtherHex(Hex hex) {
        if (hex == firstHex) return secondHex;
        if (hex == secondHex) return firstHex;
        throw new IllegalArgumentException("Hex does not belong to this edge");
    }

    public int getMovementCostTo(Hex destination) {
        if (!contains(destination)) throw new IllegalArgumentException("Destination does not belong to this edge");
        int terrainCost = destination.getTerrainType().getMovementCost();
        if (hasRoadConnection()) return Math.min(terrainCost, ROAD_MOVEMENT_COST);
        return terrainCost + (river ? RIVER_CROSSING_COST : 0);
    }

    public boolean hasRoadConnection() {
        return firstHex.hasRoad() && secondHex.hasRoad();
    }

    public int getDefenseBonus(Hex defendedHex, OwnerId defenderOwnerId) {
        return wall != null && wall.protects(defendedHex, defenderOwnerId) ? Wall.DEFENSE_BONUS : 0;
    }

    public boolean placeWall(Wall candidate, Hex protectedHex) {
        return candidate != null && candidate.placeOn(this, protectedHex);
    }

    public boolean removeWall() {
        if (wall == null) return false;
        wall.destroy();
        return true;
    }

    boolean attachWall(Wall candidate, Hex protectedHex) {
        if (wall != null || candidate == null || !candidate.canPlaceOn(this, protectedHex)) return false;
        wall = candidate;
        return true;
    }

    boolean detachWall(Wall candidate) {
        if (wall != candidate) return false;
        wall = null;
        return true;
    }

    public Hex getFirstHex() {
        return firstHex;
    }

    public Hex getSecondHex() {
        return secondHex;
    }

    public boolean hasRiver() {
        return river;
    }

    public void setRiver(boolean river) {
        this.river = river;
    }

    public Optional<Wall> getWall() {
        return Optional.ofNullable(wall);
    }

    private static int compareCoordinates(Hex first, Hex second) {
        int rowComparison = Integer.compare(first.getRow(), second.getRow());
        return rowComparison != 0 ? rowComparison : Integer.compare(first.getCol(), second.getCol());
    }
}

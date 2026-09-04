package model.climate;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ClimateState implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final int FIRST_DISASTER_ROLL_TURN = 8;

    private Season season = Season.SPRING;
    private int lastProcessedTurn;
    private int lastDisasterRollTurn;
    private int lastSeasonTransitionTurn;
    private int lastBearAttackTurn = -100;
    private DisasterEvent latestDisaster;
    private final OwnerId wildlifeOwnerId = OwnerId.create();
    private Map<MapPosition, TerrainBlockage> terrainBlockages = new LinkedHashMap<>();

    public boolean beginTurnProcessing(int endingTurn) {
        if (endingTurn <= lastProcessedTurn) return false;
        lastProcessedTurn = endingTurn;
        return true;
    }

    public boolean canRollDisaster(int endingTurn) {
        if (endingTurn < FIRST_DISASTER_ROLL_TURN) return false;
        if (endingTurn <= lastDisasterRollTurn) return false;
        lastDisasterRollTurn = endingTurn;
        return true;
    }

    public boolean advanceSeasonAfter(int endingTurn) {
        if (endingTurn % Season.LENGTH_IN_TURNS != 0 || endingTurn <= lastSeasonTransitionTurn) return false;
        season = season.next();
        lastSeasonTransitionTurn = endingTurn;
        return true;
    }

    public void recordDisaster(DisasterEvent disasterEvent) {
        latestDisaster = disasterEvent;
        if (disasterEvent.type() == DisasterType.BEAR_ATTACK) lastBearAttackTurn = disasterEvent.turn();
    }

    public boolean bearAttackIsOffCooldown(int turn) {
        return turn - lastBearAttackTurn >= 5;
    }

    public Season getSeason() {
        return season;
    }

    public int getLastProcessedTurn() {
        return lastProcessedTurn;
    }

    public Optional<DisasterEvent> getLatestDisaster() {
        return Optional.ofNullable(latestDisaster);
    }

    public OwnerId getWildlifeOwnerId() {
        return wildlifeOwnerId;
    }

    public void blockTerrain(Collection<MapPosition> positions, DisasterType cause, int blockedThroughTurn) {
        if (positions == null || cause == null || blockedThroughTurn <= 0) {
            throw new IllegalArgumentException("Invalid terrain blockage");
        }
        Map<MapPosition, TerrainBlockage> blockages = terrainBlockages();
        for (MapPosition position : positions) {
            if (position == null) continue;
            TerrainBlockage current = blockages.get(position);
            if (current == null || current.blockedThroughTurn() < blockedThroughTurn) {
                blockages.put(position, new TerrainBlockage(position, cause, blockedThroughTurn));
            }
        }
    }

    public boolean isTerrainBlocked(MapPosition position, int turn) {
        TerrainBlockage blockage = terrainBlockages().get(position);
        return blockage != null && blockage.isActiveAt(turn);
    }

    public List<TerrainBlockage> getActiveTerrainBlockages(int turn) {
        return terrainBlockages().values().stream().filter(blockage -> blockage.isActiveAt(turn)).toList();
    }

    public void clearExpiredTerrainBlockages(int turn) {
        terrainBlockages().values().removeIf(blockage -> !blockage.isActiveAt(turn));
    }

    private Map<MapPosition, TerrainBlockage> terrainBlockages() {
        if (terrainBlockages == null) terrainBlockages = new LinkedHashMap<>();
        return terrainBlockages;
    }
}

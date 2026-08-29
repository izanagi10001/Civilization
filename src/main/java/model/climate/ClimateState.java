package model.climate;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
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
}

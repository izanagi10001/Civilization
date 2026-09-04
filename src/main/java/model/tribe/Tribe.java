package model.tribe;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.Identifiable;
import model.entity.OwnerId;
import model.map.Hex;
import model.tribe.mission.TribeMission;
import model.tribe.relation.TribeRelationState;
import model.tribe.relation.TribeRelationStateFactory;
import model.tribe.relation.TribeRelationStatus;
import model.tribe.behavior.TribeBehaviorStrategy;
import model.tribe.behavior.TribeBehaviorStrategyFactory;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class Tribe implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
    private Instant createdAt;
    private final OwnerId ownerId;
    private final String name;
    private final TribeType type;
    private final Hex campHex;
    private final TribeCamp camp;
    private final TribeBehaviorStrategy behaviorStrategy;
    private TribeRelationState relationState;
    private TribeMission mission;
    private int relationScore;
    private int lastMissionOfferTurn;
    private int missionBlockedUntilTurn;
    private int lastGuardianCreationTurn;
    private int militaryIntrusionTurns;
    private int tradeRateBonusPercent;
    private boolean discovered;
    private boolean defeated;
    private boolean nextDockDiscount;

    public Tribe(String name, TribeType type, Hex campHex) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name");
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
        this.ownerId = OwnerId.create();
        this.name = name;
        this.type = Objects.requireNonNull(type, "type");
        this.campHex = Objects.requireNonNull(campHex, "campHex");
        this.camp = new TribeCamp(ownerId, id, type.getCampHitPoints());
        if (!camp.placeOn(campHex)) throw new IllegalArgumentException("Camp hex is unavailable");
        this.relationState = TribeRelationStateFactory.fromScore(0);
        this.behaviorStrategy = TribeBehaviorStrategyFactory.create(type.getBehaviorKind());
    }

    public TribeRelationStatus changeRelation(int delta) {
        TribeRelationStatus previous = relationState.getStatus();
        relationScore = Math.max(-100, Math.min(100, relationScore + delta));
        relationState = TribeRelationStateFactory.fromScore(
                relationScore, relationState.getStatus() == TribeRelationStatus.ALLIED);
        return previous;
    }

    public void declareWar() {
        relationScore = -100;
        relationState = TribeRelationStateFactory.fromScore(relationScore, false);
        cancelMission();
    }

    public boolean establishPeace() {
        if (!relationState.allowsPeaceRequest()) return false;
        relationScore = -10;
        relationState = TribeRelationStateFactory.fromScore(relationScore, false);
        return true;
    }

    public boolean formAlliance() {
        if (!relationState.allowsAllianceRequest() || relationScore < 70) return false;
        relationState = TribeRelationStateFactory.fromScore(relationScore, true);
        return relationState.getStatus() == TribeRelationStatus.ALLIED;
    }

    public boolean offerMission(int currentTurn) {
        if (defeated || currentTurn < missionBlockedUntilTurn || !relationState.allowsMission()) return false;
        if (mission != null && mission.isOpen()) return false;
        mission = new TribeMission(id, type.getMissionType(), currentTurn);
        lastMissionOfferTurn = currentTurn;
        return true;
    }

    public boolean cancelMission() {
        if (mission == null || !mission.isOpen()) return false;
        return mission.cancel();
    }

    public void blockMissionsUntil(int turn) {
        missionBlockedUntilTurn = Math.max(missionBlockedUntilTurn, turn);
    }

    public void markDefeated() {
        defeated = true;
        cancelMission();
    }

    public void discover() { discovered = true; }
    public void setMilitaryIntrusionTurns(int turns) { militaryIntrusionTurns = Math.max(0, turns); }
    public void setLastGuardianCreationTurn(int turn) { lastGuardianCreationTurn = turn; }
    public void addTradeRateBonusPercent(int percent) { tradeRateBonusPercent = Math.max(0, tradeRateBonusPercent + percent); }
    public void grantNextDockDiscount() { nextDockDiscount = true; }
    public boolean consumeNextDockDiscount() { boolean available = nextDockDiscount; nextDockDiscount = false; return available; }

    @Override
    public EntityId getId() { return id; }
    @Override
    public Instant getCreatedAt() { return EntityTime.restore(createdAt); }
    public OwnerId getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public TribeType getType() { return type; }
    public Hex getCampHex() { return campHex; }
    public TribeCamp getCamp() { return camp; }
    public TribeBehaviorStrategy getBehaviorStrategy() { return behaviorStrategy; }
    public TribeRelationState getRelationState() { return relationState; }
    public TribeRelationStatus getRelationStatus() { return relationState.getStatus(); }
    public int getRelationScore() { return relationScore; }
    public Optional<TribeMission> getMission() { return Optional.ofNullable(mission); }
    public int getLastMissionOfferTurn() { return lastMissionOfferTurn; }
    public int getMissionBlockedUntilTurn() { return missionBlockedUntilTurn; }
    public int getLastGuardianCreationTurn() { return lastGuardianCreationTurn; }
    public int getMilitaryIntrusionTurns() { return militaryIntrusionTurns; }
    public int getTradeRateBonusPercent() { return tradeRateBonusPercent; }
    public boolean isDiscovered() { return discovered; }
    public boolean isDefeated() { return defeated; }
    public boolean hasNextDockDiscount() { return nextDockDiscount; }

    @Override
    public String toString() {
        return name + " — " + relationState.getStatus().getDisplayName() + " (" + relationScore + ")";
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}

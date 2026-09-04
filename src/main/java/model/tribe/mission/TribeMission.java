package model.tribe.mission;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.Identifiable;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.Objects;

public final class TribeMission implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
    private Instant createdAt;
    private final EntityId tribeId;
    private final MissionType type;
    private final int offeredTurn;
    private int acceptedTurn;
    private int deadlineTurn;
    private int progress;
    private MissionState state;

    public TribeMission(EntityId tribeId, MissionType type, int offeredTurn) {
        if (offeredTurn <= 0) throw new IllegalArgumentException("offeredTurn");
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
        this.tribeId = Objects.requireNonNull(tribeId, "tribeId");
        this.type = Objects.requireNonNull(type, "type");
        this.offeredTurn = offeredTurn;
        this.state = new AvailableMissionState();
    }

    public boolean accept(int currentTurn) {
        if (!state.canAccept() || currentTurn < offeredTurn) return false;
        acceptedTurn = currentTurn;
        deadlineTurn = currentTurn + type.getDurationTurns();
        state = new ActiveMissionState();
        return true;
    }

    public boolean addProgress(int amount) {
        if (amount <= 0 || state.getStatus() != MissionStatus.ACTIVE) return false;
        progress = Math.min(type.getRequiredProgress(), progress + amount);
        if (progress >= type.getRequiredProgress()) state = new ReadyMissionState();
        return true;
    }

    public boolean markReady() {
        if (!state.canMarkReady()) return false;
        progress = type.getRequiredProgress();
        state = new ReadyMissionState();
        return true;
    }

    public boolean turnIn() {
        if (!state.canTurnIn()) return false;
        state = new CompletedMissionState();
        return true;
    }

    public boolean fail() {
        if (!state.canFail()) return false;
        state = new FailedMissionState();
        return true;
    }

    public boolean cancel() {
        if (!state.canCancel()) return false;
        state = new CancelledMissionState();
        return true;
    }

    public boolean isOpen() {
        return switch (state.getStatus()) {
            case AVAILABLE, ACTIVE, READY_TO_TURN_IN -> true;
            case COMPLETED, FAILED, CANCELLED -> false;
        };
    }

    @Override
    public EntityId getId() { return id; }
    @Override
    public Instant getCreatedAt() { return EntityTime.restore(createdAt); }
    public EntityId getTribeId() { return tribeId; }
    public MissionType getType() { return type; }
    public int getOfferedTurn() { return offeredTurn; }
    public int getAcceptedTurn() { return acceptedTurn; }
    public int getDeadlineTurn() { return deadlineTurn; }
    public int getProgress() { return progress; }
    public int getTurnsRemaining(int currentTurn) { return Math.max(0, deadlineTurn - currentTurn); }
    public MissionState getState() { return state; }
    public MissionStatus getStatus() { return state.getStatus(); }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}

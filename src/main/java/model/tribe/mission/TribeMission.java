package model.tribe.mission;

import model.entity.EntityId;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public final class TribeMission implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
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

    public EntityId getId() { return id; }
    public EntityId getTribeId() { return tribeId; }
    public MissionType getType() { return type; }
    public int getOfferedTurn() { return offeredTurn; }
    public int getAcceptedTurn() { return acceptedTurn; }
    public int getDeadlineTurn() { return deadlineTurn; }
    public int getProgress() { return progress; }
    public int getTurnsRemaining(int currentTurn) { return Math.max(0, deadlineTurn - currentTurn); }
    public MissionState getState() { return state; }
    public MissionStatus getStatus() { return state.getStatus(); }
}

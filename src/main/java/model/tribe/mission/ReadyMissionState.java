package model.tribe.mission;

import java.io.Serial;

public final class ReadyMissionState implements MissionState {
    @Serial
    private static final long serialVersionUID = 1L;
    @Override public MissionStatus getStatus() { return MissionStatus.READY_TO_TURN_IN; }
    @Override public boolean canTurnIn() { return true; }
    @Override public boolean canFail() { return true; }
    @Override public boolean canCancel() { return true; }
}

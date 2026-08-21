package model.tribe.mission;

import java.io.Serial;

public final class ActiveMissionState implements MissionState {
    @Serial
    private static final long serialVersionUID = 1L;
    @Override public MissionStatus getStatus() { return MissionStatus.ACTIVE; }
    @Override public boolean canMarkReady() { return true; }
    @Override public boolean canFail() { return true; }
    @Override public boolean canCancel() { return true; }
}

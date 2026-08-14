package model.tribe.mission;

import java.io.Serial;

public final class AvailableMissionState implements MissionState {
    @Serial
    private static final long serialVersionUID = 1L;
    @Override public MissionStatus getStatus() { return MissionStatus.AVAILABLE; }
    @Override public boolean canAccept() { return true; }
    @Override public boolean canCancel() { return true; }
}

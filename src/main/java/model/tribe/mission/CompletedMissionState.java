package model.tribe.mission;

import java.io.Serial;

public final class CompletedMissionState implements MissionState {
    @Serial
    private static final long serialVersionUID = 1L;
    @Override public MissionStatus getStatus() { return MissionStatus.COMPLETED; }
}

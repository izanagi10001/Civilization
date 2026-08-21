package model.tribe.mission;

import java.io.Serializable;

public interface MissionState extends Serializable {
    MissionStatus getStatus();
    default boolean canAccept() { return false; }
    default boolean canMarkReady() { return false; }
    default boolean canTurnIn() { return false; }
    default boolean canFail() { return false; }
    default boolean canCancel() { return false; }
}

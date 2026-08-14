package model.tribe.mission;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.Tribe;

public final class TribeMissionProgressService {
    public void recordPlayerVictories(GameState state, Hex battleHex, int defeatedUnits) {
        if (state == null || battleHex == null || defeatedUnits <= 0) return;
        for (Tribe tribe : state.getTribes()) {
            TribeMission mission = tribe.getMission().orElse(null);
            if (mission == null || mission.getStatus() != MissionStatus.ACTIVE
                    || mission.getType() != MissionType.MILITARY_AID
                    || HexUtils.distance(state.getGameMap(), tribe.getCampHex(), battleHex) > 5) continue;
            MissionStatus previous = mission.getStatus();
            mission.addProgress(defeatedUnits);
            if (previous != mission.getStatus() && mission.getStatus() == MissionStatus.READY_TO_TURN_IN) {
                state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                        NotificationType.MISSION_READY, tribe.getName() + " mission is ready to turn in."));
            }
        }
    }
}

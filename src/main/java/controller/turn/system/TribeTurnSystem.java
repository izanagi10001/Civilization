package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.game.GameState;
import model.map.HexUtils;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.Tribe;
import model.tribe.mission.MissionStatus;
import model.tribe.mission.TribeMission;
import model.tribe.mission.TribeMissionEvaluator;
import model.tribe.relation.TribeRelationStatus;

public final class TribeTurnSystem implements TurnEventListener {
    private final TribeMissionEvaluator missionEvaluator = new TribeMissionEvaluator();

    @Override
    public void onTurnEvent(TurnContext context) {
        for (Tribe tribe : context.state().getTribes()) {
            if (tribe.isDefeated()) continue;
            discoverIfVisible(tribe, context);
            updateMission(tribe, context);
            processMilitaryIntrusion(tribe, context);
            context.state().getUnitsOwnedBy(tribe.getOwnerId()).forEach(unit -> unit.resetActionPoints());
            tribe.getBehaviorStrategy().execute(tribe, context.state(), context.endingTurn());
        }
    }

    private void discoverIfVisible(Tribe tribe, TurnContext context) {
        if (tribe.isDiscovered() || !tribe.getCampHex().isDiscovered()) return;
        tribe.discover();
        context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                NotificationType.TRIBE_DISCOVERED, "Discovered " + tribe.getName() + "."));
    }

    private void updateMission(Tribe tribe, TurnContext context) {
        TribeMission mission = tribe.getMission().orElse(null);
        if (mission == null) return;
        if (mission.getStatus() == MissionStatus.ACTIVE
                && missionEvaluator.evaluateAutomaticObjective(context.state(), tribe, mission)) {
            context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                    NotificationType.MISSION_READY, tribe.getName() + " mission is ready to turn in."));
        }
        if (mission.getStatus() == MissionStatus.ACTIVE && context.endingTurn() >= mission.getDeadlineTurn()
                && mission.fail()) {
            TribeRelationStatus previous = tribe.getRelationStatus();
            tribe.changeRelation(-10);
            tribe.blockMissionsUntil(context.endingTurn() + 5);
            context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                    NotificationType.MISSION_FAILED, tribe.getName() + " mission failed. Relation decreased by 10."));
            publishRelationChange(context.state(), tribe, previous, context.endingTurn());
        }
    }

    private void processMilitaryIntrusion(Tribe tribe, TurnContext context) {
        if (tribe.getRelationStatus() == TribeRelationStatus.ENEMY
                || tribe.getRelationStatus() == TribeRelationStatus.ALLIED) {
            tribe.setMilitaryIntrusionTurns(0);
            return;
        }
        boolean intruding = context.state().getPlayerMilitaryUnits().stream()
                .anyMatch(unit -> HexUtils.distance(context.state().getGameMap(), tribe.getCampHex(),
                        unit.getCurrentHex()) <= 1);
        if (!intruding) {
            tribe.setMilitaryIntrusionTurns(0);
            return;
        }
        int intrusionTurns = tribe.getMilitaryIntrusionTurns() + 1;
        tribe.setMilitaryIntrusionTurns(intrusionTurns);
        if (intrusionTurns == 1) {
            context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                    NotificationType.TERRITORY_WARNING,
                    tribe.getName() + " warns that player military units must leave its territory."));
            return;
        }
        TribeRelationStatus previous = tribe.getRelationStatus();
        int penalty = previous == TribeRelationStatus.DISPLEASED ? -10 : -5;
        tribe.changeRelation(penalty);
        publishRelationChange(context.state(), tribe, previous, context.endingTurn());
        if (tribe.getRelationStatus() == TribeRelationStatus.ENEMY) {
            tribe.declareWar();
            context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                    NotificationType.WAR_DECLARED, "Territorial violations started war with "
                    + tribe.getName() + "."));
        }
    }

    private void publishRelationChange(GameState state, Tribe tribe, TribeRelationStatus previous, int turn) {
        if (previous == tribe.getRelationStatus()) return;
        state.getNotificationCenter().publish(new GameNotification(turn, NotificationType.RELATION_CHANGED,
                tribe.getName() + " is now " + tribe.getRelationStatus().getDisplayName() + "."));
    }
}

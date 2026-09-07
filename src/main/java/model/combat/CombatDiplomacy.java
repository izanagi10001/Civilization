package model.combat;

import model.game.GameState;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.Tribe;
import model.tribe.relation.TribeRelationStatus;
import model.units.Unit;

import java.util.List;
import java.util.Objects;

final class CombatDiplomacy {
    private CombatDiplomacy() {
    }

    static void declareWar(GameState state, List<? extends Unit> defenders) {
        for (Tribe tribe : defenders.stream()
                .map(defender -> state.findTribeByOwner(defender.getOwnerId()).orElse(null))
                .filter(Objects::nonNull).distinct().toList()) {
            if (tribe.getRelationStatus() == TribeRelationStatus.ENEMY) continue;
            if (tribe.getRelationStatus() == TribeRelationStatus.ALLIED) state.getHappiness().adjustInstantly(-15);
            else if (tribe.getRelationStatus() == TribeRelationStatus.FRIENDLY) state.getHappiness().adjustInstantly(-5);
            tribe.declareWar();
            state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                    NotificationType.WAR_DECLARED, "War began with " + tribe.getName() + "."));
        }
    }
}

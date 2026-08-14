package model.tribe.behavior;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.Tribe;
import model.tribe.factory.TribeUnitFactory;
import model.tribe.relation.TribeRelationStatus;
import model.units.MilitaryUnit;

import java.io.Serial;
import java.util.List;

public class DefensiveTribeBehaviorStrategy implements TribeBehaviorStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    @Override
    public TribeTurnAction execute(Tribe tribe, GameState state, int endingTurn) {
        if (tribe.isDefeated()) return TribeTurnAction.NONE;
        if (tribe.getRelationStatus() == TribeRelationStatus.ENEMY) {
            TribeTurnAction defenseAction = createGuardianIfNeeded(tribe, state, endingTurn);
            if (defenseAction != TribeTurnAction.NONE) return defenseAction;
        }
        if ((tribe.getRelationStatus() == TribeRelationStatus.FRIENDLY
                || tribe.getRelationStatus() == TribeRelationStatus.ALLIED)
                && endingTurn - tribe.getLastMissionOfferTurn() >= 5
                && tribe.offerMission(endingTurn)) {
            state.getNotificationCenter().publish(new GameNotification(endingTurn,
                    NotificationType.MISSION_AVAILABLE, tribe.getName() + " has offered a new mission."));
            return TribeTurnAction.MISSION_OFFERED;
        }
        return TribeTurnAction.NONE;
    }

    protected TribeTurnAction createGuardianIfNeeded(Tribe tribe, GameState state, int endingTurn) {
        List<MilitaryUnit> guardians = state.getUnitsOwnedBy(tribe.getOwnerId()).stream()
                .filter(MilitaryUnit.class::isInstance)
                .map(MilitaryUnit.class::cast)
                .toList();
        if (!guardians.isEmpty() || guardians.size() >= tribe.getType().getGuardianCap()
                || endingTurn - tribe.getLastGuardianCreationTurn() < 3) return TribeTurnAction.NONE;
        List<Hex> spawnHexes = HexUtils.getHexesInRadius(tribe.getCampHex().getRow(),
                tribe.getCampHex().getCol(), 1, state.getGameMap().getGrid());
        for (Hex hex : spawnHexes) {
            try {
                MilitaryUnit guardian = TribeUnitFactory.createGuardian(tribe, hex, guardians.size() + 1);
                if (state.addUnit(guardian)) {
                    tribe.setLastGuardianCreationTurn(endingTurn);
                    state.getNotificationCenter().publish(new GameNotification(endingTurn,
                            NotificationType.TRIBE_UNIT_CREATED, tribe.getName() + " created a guardian."));
                    return TribeTurnAction.GUARDIAN_CREATED;
                }
                guardian.consume();
            } catch (IllegalArgumentException ignored) {
            }
        }
        return TribeTurnAction.NONE;
    }
}

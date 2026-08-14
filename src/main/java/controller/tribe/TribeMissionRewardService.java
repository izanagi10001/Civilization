package controller.tribe;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.tribe.Tribe;
import model.tribe.mission.MissionType;
import model.tribe.mission.TribeMission;
import model.units.Swordsman;
import model.units.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class TribeMissionRewardService {
    TribeInteractionResult apply(GameState state, Tribe tribe, TribeMission mission) {
        if (!hasRewardCapacity(state, mission)) {
            return TribeInteractionResult.rejected("The treasury does not have enough free capacity for the reward.");
        }
        if (mission.getType() == MissionType.MILITARY_AID && !spawnAuxiliarySwordsmen(state)) {
            return TribeInteractionResult.rejected("Three free military positions are required for this reward.");
        }
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        mission.getType().getResourceReward().forEach(treasury::addResource);
        tribe.changeRelation(mission.getType().getRelationReward());
        if (mission.getType() == MissionType.TRADE_ROUTE_CONNECTION) tribe.addTradeRateBonusPercent(10);
        if (mission.getType() == MissionType.COASTAL_DEVELOPMENT) tribe.grantNextDockDiscount();
        return TribeInteractionResult.success("Mission reward received.");
    }

    private boolean hasRewardCapacity(GameState state, TribeMission mission) {
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        for (Map.Entry<ResourceType, Integer> reward : mission.getType().getResourceReward().entrySet()) {
            var inventory = treasury.getInventory(reward.getKey());
            if (inventory.getAmount() + reward.getValue() > inventory.getMaxCapacity()) return false;
        }
        return true;
    }

    private boolean spawnAuxiliarySwordsmen(GameState state) {
        if (state.getPlayerMilitaryUnits().size() + 3 > state.getPlayerTownHall().getMilitaryUnitCap()) return false;
        Hex townHex = state.getPlayerTownHall().getCurrentHex();
        List<Hex> spawnHexes = HexUtils.getHexesInRadius(townHex.getRow(), townHex.getCol(),
                2, state.getGameMap().getGrid());
        List<Unit> created = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            Swordsman swordsman = new Swordsman(state.getPlayerId(), null);
            Hex spawnHex = spawnHexes.stream().filter(hex -> hex.canAcceptUnit(swordsman)).findFirst().orElse(null);
            if (spawnHex == null || !swordsman.placeAt(spawnHex) || !state.addUnit(swordsman)) {
                swordsman.consume();
                created.forEach(state::removeUnit);
                return false;
            }
            created.add(swordsman);
        }
        return true;
    }
}

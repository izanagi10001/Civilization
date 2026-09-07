package model.naval;

import model.buildings.Dock;
import model.combat.CombatResolver;
import model.combat.CombatResult;
import model.combat.CombatTargetType;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.units.FishingBoat;
import model.units.MilitaryUnit;
import model.units.Pirate;
import model.units.UnitDomain;

import java.util.Comparator;
import java.util.List;

public final class PirateBehaviorService {
    public void process(GameState state, int endingTurn) {
        List<Pirate> pirates = state.getActiveUnits().stream()
                .filter(Pirate.class::isInstance)
                .map(Pirate.class::cast)
                .filter(Pirate::isAlive)
                .toList();
        for (Pirate pirate : pirates) {
            if (!pirate.beginTurn(endingTurn)) continue;
            if (attackAdjacentUnit(state, pirate, endingTurn)) continue;
            if (attackNearbyDock(state, pirate, endingTurn)) continue;
            moveRandomly(state, pirate);
        }
    }

    private boolean attackAdjacentUnit(GameState state, Pirate pirate, int turn) {
        Hex origin = pirate.getCurrentHex();
        Hex target = HexUtils.getNeighbors(pirate.getCurrentHex().getRow(), pirate.getCurrentHex().getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .filter(hex -> hex.getUnits().stream().anyMatch(state::isPlayerOwned))
                .min(Comparator.comparingInt(this::unitTargetPriority))
                .orElse(null);
        if (target == null) return false;
        CombatResult result = new CombatResolver(state).attackUnitsFor(
                pirate.getOwnerId(), pirate.getCurrentHex(), target);
        publishAttack(state, origin, target, turn, result);
        return result.successful();
    }

    private int unitTargetPriority(Hex hex) {
        if (hex.getUnits().stream().anyMatch(unit -> unit instanceof MilitaryUnit
                && unit.getDomain() == UnitDomain.NAVAL)) return 0;
        if (hex.getUnits().stream().anyMatch(FishingBoat.class::isInstance)) return 1;
        return 2;
    }

    private boolean attackNearbyDock(GameState state, Pirate pirate, int turn) {
        Hex origin = pirate.getCurrentHex();
        Dock dock = state.getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(Dock.class::isInstance)
                .map(Dock.class::cast)
                .filter(Dock::isActive)
                .filter(state::isPlayerOwned)
                .filter(candidate -> HexUtils.distance(state.getGameMap(), pirate.getCurrentHex(),
                        candidate.getCurrentHex()) <= 2)
                .min(Comparator.comparingInt(candidate -> HexUtils.distance(state.getGameMap(),
                        pirate.getCurrentHex(), candidate.getCurrentHex())))
                .orElse(null);
        if (dock == null) return false;
        CombatResult result = new CombatResolver(state).attackStructureFor(
                pirate.getOwnerId(), pirate.getCurrentHex(), dock.getCurrentHex(), CombatTargetType.BUILDING);
        publishAttack(state, origin, dock.getCurrentHex(), turn, result);
        return result.successful();
    }

    private void moveRandomly(GameState state, Pirate pirate) {
        List<Hex> choices = HexUtils.getNeighbors(pirate.getCurrentHex().getRow(), pirate.getCurrentHex().getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .filter(hex -> hex.canAcceptUnit(pirate))
                .toList();
        if (choices.isEmpty()) return;
        Hex destination = choices.get(state.getRandomSource().nextInt(choices.size()));
        int cost = state.getGameMap().getMovementCost(pirate.getCurrentHex(), destination)
                + state.getClimateState().getSeason().movementPenalty(destination.getTerrainType());
        if (cost <= pirate.getActionPoints()) {
            pirate.move(destination, cost, state.getGameMap().getGrid(), false);
        }
    }

    private void publishAttack(GameState state, Hex origin, Hex target, int turn, CombatResult result) {
        if (!result.successful()) return;
        state.getNotificationCenter().publish(new GameNotification(turn, NotificationType.PIRATE_ATTACK,
                "Pirate at " + origin.getRow() + ", " + origin.getCol()
                + " attacked hex " + target.getRow() + ", " + target.getCol() + "."));
    }
}

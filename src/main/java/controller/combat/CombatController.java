package controller.combat;

import model.combat.CombatResolver;
import model.combat.CombatResult;
import model.combat.CombatTargetType;
import model.game.GameState;
import model.map.Hex;

import java.util.Objects;

public final class CombatController {
    private final CombatResolver resolver;

    public CombatController(GameState state) {
        resolver = new CombatResolver(Objects.requireNonNull(state, "state"));
    }

    public CombatResult attackUnits(Hex attackerHex, Hex defenderHex) {
        return resolver.attackUnits(attackerHex, defenderHex);
    }

    public CombatResult attackWall(Hex attackerHex, Hex defenderHex) {
        return resolver.attackStructure(attackerHex, defenderHex, CombatTargetType.WALL);
    }

    public CombatResult attackBuilding(Hex attackerHex, Hex defenderHex) {
        return resolver.attackStructure(attackerHex, defenderHex, CombatTargetType.BUILDING);
    }
}

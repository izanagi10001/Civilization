package server.combat;

import model.combat.CombatDiceComparison;
import model.combat.CombatDieRoll;
import model.combat.CombatResult;
import model.entity.OwnerId;
import protocol.message.BattleReportBroadcast;
import server.game.AuthoritativeMatchState;
import server.game.MatchPlayer;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.Map;
import java.util.LinkedHashMap;

public final class BattleReportFactory {
    private final Clock clock;
    private final Supplier<UUID> identifiers;

    public BattleReportFactory(Clock clock) {
        this(clock, UUID::randomUUID);
    }

    public BattleReportFactory(Clock clock, Supplier<UUID> identifiers) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public BattleReportBroadcast create(
            AuthoritativeMatchState state,
            OwnerId attackerPlayerId,
            PvpCombatOutcome outcome
    ) {
        Objects.requireNonNull(state, "state");
        MatchPlayer attacker = state.requirePlayer(attackerPlayerId);
        MatchPlayer defender = state.requirePlayer(outcome.defenderPlayerId());
        CombatResult result = outcome.result();
        return new BattleReportBroadcast(
                Objects.requireNonNull(identifiers.get(), "generated battle report identifier").toString(),
                clock.instant(), state.id().toString(), state.round(), attacker.playerId().toString(),
                attacker.username(), defender.playerId().toString(), defender.username(),
                result.targetType().name(), result.attackerRolls().stream().map(BattleReportFactory::roll).toList(),
                result.defenderRolls().stream().map(BattleReportFactory::roll).toList(),
                result.comparisons().stream().map(BattleReportFactory::comparison).toList(),
                result.attackerHitsTaken(), result.defenderHitsTaken(), result.structureDamage(),
                result.defeatedUnitIds().stream().map(Object::toString).toList(),
                result.structureDestroyed(), summary(attacker.username(), result));
    }

    public Map<String, String> actionDetails(BattleReportBroadcast report) {
        BattleReportBroadcast value = Objects.requireNonNull(report, "report");
        LinkedHashMap<String, String> details = new LinkedHashMap<>();
        details.put("battleReportId", value.id());
        details.put("targetType", value.targetType());
        details.put("defenderPlayerId", value.defenderPlayerId());
        details.put("attackerRolls", String.join(",", value.attackerRolls()));
        details.put("defenderRolls", String.join(",", value.defenderRolls()));
        details.put("comparisons", String.join(",", value.comparisons()));
        details.put("attackerHitsTaken", String.valueOf(value.attackerHitsTaken()));
        details.put("defenderHitsTaken", String.valueOf(value.defenderHitsTaken()));
        details.put("structureDamage", String.valueOf(value.structureDamage()));
        details.put("defeatedUnitIds", String.join(",", value.defeatedUnitIds()));
        details.put("structureDestroyed", String.valueOf(value.structureDestroyed()));
        return Map.copyOf(details);
    }

    private static String roll(CombatDieRoll roll) {
        return roll.unitKind().name() + ':' + roll.naturalValue()
                + (roll.modifier() == 0 ? "" : "+" + roll.modifier()) + '=' + roll.value();
    }

    private static String comparison(CombatDiceComparison comparison) {
        return comparison.attackerRoll().value() + " vs " + comparison.defenderRoll().value()
                + " -> " + comparison.winner().name();
    }

    private static String summary(String attacker, CombatResult result) {
        if (result.targetType() == model.combat.CombatTargetType.UNIT_STACK) {
            return attacker + " attacked: attacker lost " + result.attackerHitsTaken()
                    + " combat hits, defender lost " + result.defenderHitsTaken() + ".";
        }
        return attacker + " attacked a " + result.targetType().name().toLowerCase(java.util.Locale.ROOT)
                + " for " + result.structureDamage() + " damage"
                + (result.structureDestroyed() ? " and destroyed it." : ".");
    }
}

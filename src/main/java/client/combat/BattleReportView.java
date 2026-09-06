package client.combat;

import protocol.message.BattleReportBroadcast;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record BattleReportView(
        String id,
        Instant createdAt,
        int round,
        String attackerUsername,
        String defenderUsername,
        String targetType,
        List<String> attackerRolls,
        List<String> defenderRolls,
        List<String> comparisons,
        int attackerHitsTaken,
        int defenderHitsTaken,
        int structureDamage,
        List<String> defeatedUnitIds,
        boolean structureDestroyed,
        String summary
) {
    public BattleReportView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(attackerUsername, "attackerUsername");
        Objects.requireNonNull(defenderUsername, "defenderUsername");
        Objects.requireNonNull(targetType, "targetType");
        attackerRolls = List.copyOf(attackerRolls);
        defenderRolls = List.copyOf(defenderRolls);
        comparisons = List.copyOf(comparisons);
        defeatedUnitIds = List.copyOf(defeatedUnitIds);
        Objects.requireNonNull(summary, "summary");
    }

    public static BattleReportView from(BattleReportBroadcast report) {
        BattleReportBroadcast value = Objects.requireNonNull(report, "report");
        return new BattleReportView(value.id(), value.createdAt(), value.round(),
                value.attackerUsername(), value.defenderUsername(), value.targetType(),
                value.attackerRolls(), value.defenderRolls(), value.comparisons(),
                value.attackerHitsTaken(), value.defenderHitsTaken(), value.structureDamage(),
                value.defeatedUnitIds(), value.structureDestroyed(), value.summary());
    }
}

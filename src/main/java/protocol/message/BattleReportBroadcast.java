package protocol.message;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record BattleReportBroadcast(
        String id,
        Instant createdAt,
        String matchId,
        int round,
        String attackerPlayerId,
        String attackerUsername,
        String defenderPlayerId,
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
) implements ProtocolMessage {
    public BattleReportBroadcast {
        id = MessageFields.requireText(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        matchId = MessageFields.requireText(matchId, "matchId");
        if (round < 1) throw new IllegalArgumentException("round must be positive");
        attackerPlayerId = MessageFields.requireText(attackerPlayerId, "attackerPlayerId");
        attackerUsername = MessageFields.requireText(attackerUsername, "attackerUsername");
        defenderPlayerId = MessageFields.requireText(defenderPlayerId, "defenderPlayerId");
        defenderUsername = MessageFields.requireText(defenderUsername, "defenderUsername");
        targetType = MessageFields.requireToken(targetType, "targetType");
        attackerRolls = immutable(attackerRolls, "attackerRolls");
        defenderRolls = immutable(defenderRolls, "defenderRolls");
        comparisons = immutable(comparisons, "comparisons");
        if (attackerHitsTaken < 0 || defenderHitsTaken < 0 || structureDamage < 0) {
            throw new IllegalArgumentException("battle damage values cannot be negative");
        }
        defeatedUnitIds = immutable(defeatedUnitIds, "defeatedUnitIds");
        summary = MessageFields.requireText(summary, "summary");
    }

    private static List<String> immutable(List<String> values, String field) {
        List<String> copy = List.copyOf(Objects.requireNonNull(values, field));
        if (copy.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalArgumentException(field + " cannot contain blank values");
        }
        return copy;
    }
}

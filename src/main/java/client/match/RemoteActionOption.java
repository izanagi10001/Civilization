package client.match;

import java.util.Objects;

public record RemoteActionOption(
        String action,
        String subjectId,
        String target,
        String label,
        boolean enabled,
        String reason,
        String cost
) {
    public RemoteActionOption {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(subjectId, "subjectId");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(cost, "cost");
    }

    public String selectionKey() {
        return action + ':' + subjectId + ':' + target;
    }

    @Override
    public String toString() {
        return label;
    }
}

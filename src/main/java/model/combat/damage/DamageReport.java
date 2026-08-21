package model.combat.damage;

import model.entity.EntityId;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

public record DamageReport(int hitsApplied, List<EntityId> defeatedUnitIds) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public DamageReport {
        if (hitsApplied < 0) throw new IllegalArgumentException("hitsApplied");
        defeatedUnitIds = List.copyOf(defeatedUnitIds);
    }
}

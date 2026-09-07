package model.combat.damage;

import model.entity.EntityId;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

public record DamageReport(int hitsApplied, int hitPointDamage, List<EntityId> defeatedUnitIds)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public DamageReport {
        if (hitsApplied < 0 || hitPointDamage < 0) throw new IllegalArgumentException("damage values");
        defeatedUnitIds = List.copyOf(defeatedUnitIds);
    }

    public DamageReport(int hitsApplied, List<EntityId> defeatedUnitIds) {
        this(hitsApplied, 0, defeatedUnitIds);
    }
}

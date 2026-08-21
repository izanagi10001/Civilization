package model.combat;

import model.entity.OwnedEntity;

import java.io.Serializable;

public interface CombatStructure extends OwnedEntity, Serializable {
    int applyDamage(int damage);
    int applySiegeDamage(int damage);
    int getHitPoints();
    int getMaxHitPoints();
    boolean isActive();
}

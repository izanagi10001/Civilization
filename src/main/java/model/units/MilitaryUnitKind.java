package model.units;

public enum MilitaryUnitKind {
    SWORDSMAN(2, 1, 10, 100, 1, true, true),
    ARCHER(2, 2, 6, 100, 1, true, true),
    CAVALRY(1, 1, 8, 100, 2, true, true),
    CATAPULT(1, 2, 20, 50, 50, false, true),
    GALLEY(2, 1, 12, 120, 2, true, true),
    PIRATE(1, 2, 10, 100, 1, true, true),
    BEAR(2, 1, 0, 120, 1, true, true);

    private final int stackLimit;
    private final int attackRange;
    private final int structureDamage;
    private final int hitPointCapacity;
    private final int combatHitCapacity;
    private final boolean rollsWhenAttackingUnits;
    private final boolean rollsWhenDefendingUnits;

    MilitaryUnitKind(int stackLimit, int attackRange, int structureDamage, int hitPointCapacity, int combatHitCapacity,
                     boolean rollsWhenAttackingUnits, boolean rollsWhenDefendingUnits) {
        this.stackLimit = stackLimit;
        this.attackRange = attackRange;
        this.structureDamage = structureDamage;
        this.hitPointCapacity = hitPointCapacity;
        this.combatHitCapacity = combatHitCapacity;
        this.rollsWhenAttackingUnits = rollsWhenAttackingUnits;
        this.rollsWhenDefendingUnits = rollsWhenDefendingUnits;
    }

    public int getStackLimit() {
        return stackLimit;
    }

    public int getAttackRange() {
        return attackRange;
    }

    public int getStructureDamage() {
        return structureDamage;
    }

    public int getCivilianDamage() {
        return this == BEAR ? Bear.ATTACK_DAMAGE : structureDamage;
    }

    public int getHitPointCapacity() {
        return hitPointCapacity;
    }

    public int getCombatHitCapacity() {
        return combatHitCapacity;
    }

    public boolean rollsWhenAttackingUnits() {
        return rollsWhenAttackingUnits;
    }

    public boolean rollsWhenDefendingUnits() {
        return rollsWhenDefendingUnits;
    }
}

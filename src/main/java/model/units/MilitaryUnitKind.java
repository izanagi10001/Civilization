package model.units;

public enum MilitaryUnitKind {
    SWORDSMAN(2, 1, 10, true, true),
    ARCHER(2, 2, 6, true, true),
    CAVALRY(1, 1, 8, true, true),
    CATAPULT(1, 2, 20, false, true),
    BEAR(2, 1, 0, true, true);

    private final int stackLimit;
    private final int attackRange;
    private final int structureDamage;
    private final boolean rollsWhenAttackingUnits;
    private final boolean rollsWhenDefendingUnits;

    MilitaryUnitKind(int stackLimit, int attackRange, int structureDamage,
                     boolean rollsWhenAttackingUnits, boolean rollsWhenDefendingUnits) {
        this.stackLimit = stackLimit;
        this.attackRange = attackRange;
        this.structureDamage = structureDamage;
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
        return this == BEAR ? 20 : structureDamage;
    }

    public boolean rollsWhenAttackingUnits() {
        return rollsWhenAttackingUnits;
    }

    public boolean rollsWhenDefendingUnits() {
        return rollsWhenDefendingUnits;
    }
}

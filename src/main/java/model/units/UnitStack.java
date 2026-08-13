package model.units;

import model.entity.EntityId;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class UnitStack implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final List<Unit> units = new ArrayList<>();
    private static final int MAX_MILITARY_UNITS = 3;

    public boolean canAdd(Unit candidate) {
        if (candidate == null || !candidate.isAlive() || contains(candidate.getId())) {
            return false;
        }
        if (!units.isEmpty() && units.stream().anyMatch(unit -> !unit.isOwnedBy(candidate.getOwnerId()))) {
            return false;
        }
        if (candidate instanceof MilitaryUnit militaryUnit) {
            long militaryCount = units.stream().filter(MilitaryUnit.class::isInstance).count();
            if (militaryCount >= MAX_MILITARY_UNITS) return false;
            long sameKindCount = units.stream()
                    .filter(MilitaryUnit.class::isInstance)
                    .map(MilitaryUnit.class::cast)
                    .filter(unit -> unit.getKind() == militaryUnit.getKind())
                    .count();
            return sameKindCount < militaryUnit.getKind().getStackLimit();
        }
        return true;
    }

    public boolean add(Unit candidate) {
        return canAdd(candidate) && units.add(candidate);
    }

    public boolean remove(Unit unit) {
        return unit != null && remove(unit.getId());
    }

    public boolean remove(EntityId unitId) {
        return unitId != null && units.removeIf(unit -> unit.getId().equals(unitId));
    }

    public boolean contains(Unit unit) {
        return unit != null && contains(unit.getId());
    }

    public boolean contains(EntityId unitId) {
        return unitId != null && units.stream().anyMatch(unit -> unit.getId().equals(unitId));
    }

    public Optional<Unit> find(EntityId unitId) {
        if (unitId == null) return Optional.empty();
        return units.stream().filter(unit -> unit.getId().equals(unitId)).findFirst();
    }

    public Optional<Unit> first() {
        return units.stream().findFirst();
    }

    public List<Unit> asList() {
        return List.copyOf(units);
    }

    public int size() {
        return units.size();
    }

    public boolean isEmpty() {
        return units.isEmpty();
    }
}

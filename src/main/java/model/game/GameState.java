package model.game;

import model.buildings.TownHall;
import model.entity.EntityId;
import model.entity.OwnedEntity;
import model.entity.OwnerId;
import model.map.GameMap;
import model.random.RandomSource;
import model.units.Unit;
import model.units.MilitaryUnit;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Serializable aggregate root for every mutable piece of game state. */
public final class GameState implements Serializable {
    @Serial
    private static final long serialVersionUID = 3L;

    private final OwnerId playerId;
    private final RandomSource randomSource;
    private final GameMap gameMap;
    private final TownHall playerTownHall;
    private final List<Unit> activeUnits;
    private int currentTurn;

    public GameState(GameMap gameMap, OwnerId playerId, RandomSource randomSource,
                     TownHall playerTownHall, List<Unit> activeUnits) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.playerTownHall = Objects.requireNonNull(playerTownHall, "playerTownHall");
        if (!playerTownHall.isOwnedBy(playerId)) {
            throw new IllegalArgumentException("The player must own the town hall");
        }
        this.activeUnits = new ArrayList<>(Objects.requireNonNull(activeUnits, "activeUnits"));
        this.currentTurn = 1;
    }

    public GameMap getGameMap() {
        return gameMap;
    }

    public OwnerId getPlayerId() {
        return playerId;
    }

    public RandomSource getRandomSource() {
        return randomSource;
    }

    public long getSeed() {
        return randomSource.getInitialSeed();
    }

    public TownHall getPlayerTownHall() {
        return playerTownHall;
    }

    public List<Unit> getActiveUnits() {
        return Collections.unmodifiableList(activeUnits);
    }

    public List<Unit> getUnitsOwnedBy(OwnerId ownerId) {
        OwnerId targetOwnerId = Objects.requireNonNull(ownerId, "ownerId");
        return activeUnits.stream()
                .filter(Unit::isAlive)
                .filter(unit -> unit.isOwnedBy(targetOwnerId))
                .toList();
    }

    public List<Unit> getPlayerUnits() {
        return getUnitsOwnedBy(playerId);
    }

    public List<MilitaryUnit> getPlayerMilitaryUnits() {
        return getPlayerUnits().stream()
                .filter(MilitaryUnit.class::isInstance)
                .map(MilitaryUnit.class::cast)
                .toList();
    }

    public int getCurrentTurn() {
        return currentTurn;
    }

    public boolean addUnit(Unit unit) {
        return unit != null
                && unit.isAlive()
                && unit.getCurrentHex() != null
                && unit.getCurrentHex().containsUnit(unit)
                && findUnit(unit.getId()).isEmpty()
                && activeUnits.add(unit);
    }

    public boolean removeUnit(Unit unit) {
        return unit != null && removeUnit(unit.getId());
    }

    public boolean removeUnit(EntityId unitId) {
        Optional<Unit> unit = findUnit(unitId);
        if (unit.isEmpty()) return false;
        unit.get().consume();
        return activeUnits.remove(unit.get());
    }

    public Optional<Unit> findUnit(EntityId unitId) {
        if (unitId == null) return Optional.empty();
        return activeUnits.stream().filter(unit -> unit.getId().equals(unitId)).findFirst();
    }

    public boolean isPlayerOwned(OwnedEntity entity) {
        return entity != null && entity.isOwnedBy(playerId);
    }

    public void purgeDeadUnits() {
        activeUnits.removeIf(unit -> {
            if (unit.isAlive()) return false;
            unit.consume();
            return true;
        });
    }

    public void advanceTurn() {
        currentTurn++;
    }
}

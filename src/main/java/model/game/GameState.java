package model.game;

import model.buildings.Building;
import model.buildings.TownHall;
import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.Identifiable;
import model.entity.OwnedEntity;
import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.random.RandomSource;
import model.notification.NotificationCenter;
import model.tribe.Tribe;
import model.tribe.TribeCamp;
import model.tribe.TribeType;
import model.tribe.relation.TribeRelationStatus;
import model.trade.TradeLedger;
import model.units.Unit;
import model.units.MilitaryUnit;
import model.climate.ClimateState;
import model.happiness.EmpireHappiness;
import model.economy.FoodSecurityState;
import model.economy.ResourceFlowReport;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Serializable aggregate root for every mutable piece of game state. */
public final class GameState implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 6L;

    private EntityId id;
    private Instant createdAt;
    private final OwnerId playerId;
    private final RandomSource randomSource;
    private final GameMap gameMap;
    private final TownHall playerTownHall;
    private final List<Unit> activeUnits;
    private final List<Tribe> tribes;
    private final NotificationCenter notificationCenter;
    private final TradeLedger tradeLedger;
    private final EmpireHappiness happiness;
    private final ClimateState climateState;
    private FoodSecurityState foodSecurityState;
    private ResourceFlowReport resourceFlowReport;
    private int currentTurn;

    public GameState(GameMap gameMap, OwnerId playerId, RandomSource randomSource,
                     TownHall playerTownHall, List<Unit> activeUnits) {
        this(gameMap, playerId, randomSource, playerTownHall, activeUnits, List.of());
    }

    public GameState(GameMap gameMap, OwnerId playerId, RandomSource randomSource,
                     TownHall playerTownHall, List<Unit> activeUnits, List<Tribe> tribes) {
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.playerTownHall = Objects.requireNonNull(playerTownHall, "playerTownHall");
        if (!playerTownHall.isOwnedBy(playerId)) {
            throw new IllegalArgumentException("The player must own the town hall");
        }
        this.activeUnits = new ArrayList<>(Objects.requireNonNull(activeUnits, "activeUnits"));
        this.tribes = new ArrayList<>(Objects.requireNonNull(tribes, "tribes"));
        this.notificationCenter = new NotificationCenter();
        this.tradeLedger = new TradeLedger();
        this.happiness = new EmpireHappiness();
        this.climateState = new ClimateState();
        this.foodSecurityState = new FoodSecurityState();
        this.resourceFlowReport = ResourceFlowReport.empty();
        this.currentTurn = 1;
    }

    public GameMap getGameMap() {
        return gameMap;
    }

    @Override
    public EntityId getId() {
        return id;
    }

    @Override
    public Instant getCreatedAt() {
        return EntityTime.restore(createdAt);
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

    public List<Tribe> getTribes() {
        return Collections.unmodifiableList(tribes);
    }

    public List<Tribe> getKnownTribes() {
        return tribes.stream().filter(Tribe::isDiscovered).filter(tribe -> !tribe.isDefeated()).toList();
    }

    public NotificationCenter getNotificationCenter() {
        return notificationCenter;
    }

    public TradeLedger getTradeLedger() {
        return tradeLedger;
    }

    public EmpireHappiness getHappiness() {
        return happiness;
    }

    public ClimateState getClimateState() {
        return climateState;
    }

    public FoodSecurityState getFoodSecurityState() {
        if (foodSecurityState == null) foodSecurityState = new FoodSecurityState();
        return foodSecurityState;
    }

    public ResourceFlowReport getResourceFlowReport() {
        if (resourceFlowReport == null) resourceFlowReport = ResourceFlowReport.empty();
        return resourceFlowReport;
    }

    public void setResourceFlowReport(ResourceFlowReport resourceFlowReport) {
        this.resourceFlowReport = Objects.requireNonNull(resourceFlowReport, "resourceFlowReport");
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

    public Optional<Tribe> findTribe(EntityId tribeId) {
        if (tribeId == null) return Optional.empty();
        return tribes.stream().filter(tribe -> tribe.getId().equals(tribeId)).findFirst();
    }

    public Optional<Building> findBuilding(EntityId buildingId) {
        if (buildingId == null) return Optional.empty();
        return gameMap.getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(Objects::nonNull)
                .filter(building -> building.getId().equals(buildingId))
                .findFirst();
    }

    public Optional<Tribe> findTribeByOwner(OwnerId ownerId) {
        if (ownerId == null) return Optional.empty();
        return tribes.stream().filter(tribe -> tribe.getOwnerId().equals(ownerId)).findFirst();
    }

    public Optional<Tribe> findTribeByCamp(TribeCamp camp) {
        if (camp == null) return Optional.empty();
        return findTribe(camp.getTribeId());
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

    public boolean isAlliedWithPlayer(OwnedEntity entity) {
        if (entity == null) return false;
        return findTribeByOwner(entity.getOwnerId())
                .map(tribe -> tribe.getRelationStatus() == TribeRelationStatus.ALLIED && !tribe.isDefeated())
                .orElse(false);
    }

    public boolean hasActiveAlliance(TribeType type) {
        return type != null && tribes.stream()
                .anyMatch(tribe -> tribe.getType() == type && !tribe.isDefeated()
                        && tribe.getRelationStatus() == TribeRelationStatus.ALLIED);
    }

    public boolean isNearAlliedCamp(TribeType type, Hex hex, int radius) {
        if (type == null || hex == null || radius < 0) return false;
        return tribes.stream()
                .filter(tribe -> tribe.getType() == type && !tribe.isDefeated())
                .filter(tribe -> tribe.getRelationStatus() == TribeRelationStatus.ALLIED)
                .anyMatch(tribe -> model.map.HexUtils.distance(gameMap, tribe.getCampHex(), hex) <= radius);
    }

    public int getGlobalTradeRateBonusPercent() {
        return tribes.stream()
                .filter(tribe -> !tribe.isDefeated())
                .anyMatch(tribe -> tribe.getType() == TribeType.TRADER
                        && tribe.getRelationStatus() == TribeRelationStatus.ALLIED) ? 10 : 0;
    }

    public boolean isPlayerAllowedToUse(Hex hex) {
        if (hex == null) return false;
        for (Tribe tribe : tribes) {
            if (tribe.isDefeated() || tribe.getRelationStatus() == TribeRelationStatus.ALLIED) continue;
            if (model.map.HexUtils.distance(gameMap, tribe.getCampHex(), hex) <= 1) return false;
        }
        return true;
    }

    public void advanceTurn() {
        currentTurn++;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (id == null) id = new EntityId(playerId.value());
        createdAt = EntityTime.restore(createdAt);
    }
}

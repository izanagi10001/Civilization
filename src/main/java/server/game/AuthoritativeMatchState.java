package server.game;

import controller.TurnController;
import model.buildings.Building;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;
import server.visibility.VisibleAreaCalculator;
import server.diplomacy.PlayerDiplomacy;
import server.diplomacy.PlayerRelationStatus;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;
import server.trade.PlayerTradeLedger;
import server.trade.PlayerTradeOffer;
import server.trade.TradeOfferId;
import model.resources.Treasury;
import server.item.ApothecaryTurnProcessor;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class AuthoritativeMatchState implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final MatchId id;
    private final Instant createdAt;
    private final String lobbyId;
    private final String mapId;
    private final GameMap gameMap;
    private final LinkedHashMap<OwnerId, MatchPlayer> players;
    private final List<OwnerId> turnOrder;
    private final LinkedHashMap<MapPosition, OwnerId> territoryOwners;
    private int activePlayerIndex;
    private int round;
    private long revision;
    private PlayerDiplomacy diplomacy;
    private PlayerTradeLedger trades;
    private MatchStatus status;
    private OwnerId winnerId;
    private LinkedHashSet<OwnerId> eliminatedPlayers;
    private LinkedHashSet<OwnerId> fullMapVisionPlayers;

    public AuthoritativeMatchState(
            MatchId id,
            Instant createdAt,
            String lobbyId,
            String mapId,
            GameMap gameMap,
            List<MatchPlayer> players,
            Map<MapPosition, OwnerId> territoryOwners
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.lobbyId = requireText(lobbyId, "lobbyId");
        this.mapId = requireText(mapId, "mapId");
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        List<MatchPlayer> orderedPlayers = List.copyOf(Objects.requireNonNull(players, "players"));
        if (orderedPlayers.size() < 2 || orderedPlayers.size() > 4) {
            throw new IllegalArgumentException("a match requires two to four players");
        }
        this.players = new LinkedHashMap<>();
        for (MatchPlayer player : orderedPlayers) {
            if (this.players.putIfAbsent(player.playerId(), player) != null) {
                throw new IllegalArgumentException("duplicate match player");
            }
        }
        this.turnOrder = List.copyOf(this.players.keySet());
        diplomacy = new PlayerDiplomacy(turnOrder);
        trades = new PlayerTradeLedger(turnOrder);
        status = MatchStatus.ACTIVE;
        eliminatedPlayers = new LinkedHashSet<>();
        fullMapVisionPlayers = new LinkedHashSet<>();
        this.territoryOwners = new LinkedHashMap<>(Objects.requireNonNull(territoryOwners, "territoryOwners"));
        activePlayerIndex = 0;
        round = 1;
        revision = 1;
        refreshExploration();
    }

    public void endTurn(OwnerId playerId) {
        endTurn(playerId, Instant.now());
    }

    public void endTurn(OwnerId playerId, Instant now) {
        if (finished()) throw new IllegalStateException("match has finished");
        requireActivePlayer(playerId);
        Objects.requireNonNull(now, "now");
        processActivePlayerAndAdvance(now);
        int skipped = 0;
        while (skipped < turnOrder.size() - 1
                && (isEliminated(activePlayerId())
                || requirePlayer(activePlayerId()).reconnectWindowExpired(now))) {
            processActivePlayerAndAdvance(now);
            skipped++;
        }
        refreshExploration();
        advanceRevision();
    }

    private void processActivePlayerAndAdvance(Instant now) {
        MatchPlayer player = requirePlayer(activePlayerId());
        if (!isEliminated(player.playerId())) {
            int endingTurn = player.gameState().getCurrentTurn();
            new TurnController(player.gameState()).endTurn();
            new ApothecaryTurnProcessor().completeTurn(player, endingTurn, now);
        }
        activePlayerIndex = (activePlayerIndex + 1) % turnOrder.size();
        if (activePlayerIndex == 0) round = Math.incrementExact(round);
    }

    public boolean disconnectPlayer(OwnerId playerId, Instant occurredAt, Duration gracePeriod) {
        return requirePlayer(playerId).disconnect(occurredAt, gracePeriod);
    }

    public boolean reconnectPlayer(OwnerId playerId) {
        return requirePlayer(playerId).reconnect();
    }

    public void refreshExploration() {
        VisibleAreaCalculator calculator = new VisibleAreaCalculator();
        for (MatchPlayer player : players.values()) {
            player.remember(visibleHexes(player.playerId(), calculator));
        }
    }

    public Set<MapPosition> visibleHexes(OwnerId playerId) {
        return visibleHexes(playerId, new VisibleAreaCalculator());
    }

    private Set<MapPosition> visibleHexes(OwnerId playerId, VisibleAreaCalculator calculator) {
        requirePlayer(playerId);
        if (fullMapVisionPlayers.contains(playerId)) {
            return gameMap.getAllHexes().stream()
                    .map(hex -> new MapPosition(hex.getRow(), hex.getCol()))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        }
        LinkedHashSet<MapPosition> visible = new LinkedHashSet<>();
        visible.addAll(privateVisibleHexes(playerId, calculator));
        for (OwnerId allyId : diplomacy().alliesOf(playerId)) {
            visible.addAll(privateVisibleHexes(allyId, calculator));
        }
        return Set.copyOf(visible);
    }

    private Set<MapPosition> privateVisibleHexes(
            OwnerId playerId,
            VisibleAreaCalculator calculator
    ) {
        MatchPlayer player = requirePlayer(playerId);
        LinkedHashSet<MapPosition> visible = new LinkedHashSet<>();
        for (Hex hex : gameMap.getAllHexes()) {
            Building building = hex.getBuilding();
            if (building != null && building.isActive() && building.isOwnedBy(playerId)) {
                visible.addAll(calculator.calculate(gameMap, hex, building.getVisionRadius()));
            }
        }
        for (Unit unit : player.gameState().getPlayerUnits()) {
            if (unit.isAlive() && unit.getCurrentHex() != null) {
                visible.addAll(calculator.calculate(gameMap, unit.getCurrentHex(), unit.getVisionRadius()));
            }
        }
        return Set.copyOf(visible);
    }

    public Optional<Unit> findUnit(String unitId) {
        if (unitId == null || unitId.isBlank()) return Optional.empty();
        return players.values().stream()
                .flatMap(player -> player.gameState().getActiveUnits().stream())
                .filter(unit -> unit.getId().toString().equals(unitId.trim()))
                .findFirst();
    }

    public Optional<OwnerId> findUnitOwner(String unitId) {
        return findUnit(unitId).map(Unit::getOwnerId);
    }

    public void purgeDeadUnits() {
        players.values().forEach(player -> player.gameState().purgeDeadUnits());
    }

    public PlayerRelationStatus relation(OwnerId first, OwnerId second) {
        return diplomacy().relation(first, second);
    }

    public boolean declareWar(OwnerId declarer, OwnerId target) {
        requirePlayer(declarer);
        requirePlayer(target);
        boolean changed = diplomacy().declareWar(declarer, target);
        if (changed) cancelTradesBetween(declarer, target);
        return changed;
    }

    public boolean areEnemies(OwnerId first, OwnerId second) {
        return diplomacy().areEnemies(first, second);
    }

    public void requestAlliance(AllianceRequest request) {
        requirePlayer(request.requesterId());
        requirePlayer(request.recipientId());
        diplomacy().requestAlliance(request);
    }

    public Optional<AllianceRequest> allianceRequest(AllianceRequestId requestId) {
        return diplomacy().allianceRequest(requestId);
    }

    public List<AllianceRequest> allianceRequestsFor(OwnerId viewer) {
        requirePlayer(viewer);
        return diplomacy().allianceRequestsFor(viewer);
    }

    public boolean hasPendingAllianceBetween(OwnerId first, OwnerId second) {
        return diplomacy().hasPendingAllianceBetween(first, second);
    }

    public boolean acceptAlliance(AllianceRequestId requestId, OwnerId recipient) {
        requirePlayer(recipient);
        boolean changed = diplomacy().acceptAlliance(requestId, recipient);
        if (changed) refreshExploration();
        return changed;
    }

    public void rejectAlliance(AllianceRequestId requestId, OwnerId recipient) {
        requirePlayer(recipient);
        diplomacy().rejectAlliance(requestId, recipient);
    }

    public boolean breakAlliance(OwnerId actor, OwnerId other) {
        requirePlayer(actor);
        requirePlayer(other);
        return diplomacy().breakAlliance(actor, other);
    }

    public boolean areAllied(OwnerId first, OwnerId second) {
        return diplomacy().areAllied(first, second);
    }

    public List<OwnerId> alliesOf(OwnerId playerId) {
        return diplomacy().alliesOf(playerId);
    }

    public void createTradeOffer(PlayerTradeOffer offer) {
        PlayerTradeOffer value = Objects.requireNonNull(offer, "offer");
        Treasury requester = treasury(value.requesterId());
        if (!requester.reserve(value.offeredResources())) {
            throw new IllegalStateException("offered resources became unavailable before reservation");
        }
        try {
            trades().add(value);
        } catch (RuntimeException failure) {
            requester.releaseReservation(value.offeredResources());
            throw failure;
        }
    }

    public Optional<PlayerTradeOffer> tradeOffer(TradeOfferId offerId) {
        return trades().find(offerId);
    }

    public List<PlayerTradeOffer> tradeOffersFor(OwnerId viewer) {
        requirePlayer(viewer);
        return trades().offersFor(viewer);
    }

    public void acceptTradeOffer(TradeOfferId offerId, OwnerId recipientId) {
        PlayerTradeOffer offer = trades().requireRecipient(offerId, recipientId);
        Treasury requester = treasury(offer.requesterId());
        Treasury recipient = treasury(offer.recipientId());
        if (!recipient.canAfford(offer.requestedResources())
                || !recipient.canStore(offer.offeredResources())
                || !requester.canStore(offer.requestedResources())) {
            throw new IllegalStateException("validated trade settlement became invalid");
        }
        if (!recipient.spend(offer.requestedResources())) {
            throw new IllegalStateException("requested resources became unavailable during settlement");
        }
        if (!requester.commitReservation(offer.offeredResources())) {
            recipient.refund(offer.requestedResources());
            throw new IllegalStateException("reserved resources became unavailable during settlement");
        }
        recipient.refund(offer.offeredResources());
        requester.refund(offer.requestedResources());
        trades().remove(offer);
    }

    public void rejectTradeOffer(TradeOfferId offerId, OwnerId recipientId) {
        PlayerTradeOffer offer = trades().requireRecipient(offerId, recipientId);
        releaseAndRemove(offer);
    }

    public void cancelTradeOffer(TradeOfferId offerId, OwnerId requesterId) {
        PlayerTradeOffer offer = trades().requireRequester(offerId, requesterId);
        releaseAndRemove(offer);
    }

    public void advanceRevision() {
        revision = Math.incrementExact(revision);
    }

    public void resolveDefeatedPlayers() {
        if (finished()) return;
        for (MatchPlayer player : players.values()) {
            OwnerId playerId = player.playerId();
            if (!player.gameState().getPlayerTownHall().isActive() && eliminatedPlayers.add(playerId)) {
                player.gameState().getActiveUnits().forEach(Unit::consume);
                purgeDeadUnits();
                List.copyOf(trades().offersFor(playerId)).forEach(this::releaseAndRemove);
            }
        }
        List<OwnerId> survivors = turnOrder.stream().filter(id -> !eliminatedPlayers.contains(id)).toList();
        if (survivors.size() <= 1) {
            status = MatchStatus.FINISHED;
            winnerId = survivors.isEmpty() ? null : survivors.get(0);
        }
    }

    public MatchStatus status() { return status; }
    public boolean finished() { return status == MatchStatus.FINISHED; }
    public boolean isEliminated(OwnerId playerId) { return eliminatedPlayers.contains(playerId); }
    public Set<OwnerId> eliminatedPlayers() { return Set.copyOf(eliminatedPlayers); }
    public Optional<OwnerId> winnerId() { return Optional.ofNullable(winnerId); }
    public OwnerId hostPlayerId() { return turnOrder.get(0); }
    public boolean hasFullMapVision(OwnerId playerId) { return fullMapVisionPlayers.contains(playerId); }
    public void grantFullMapVision(OwnerId playerId) {
        requirePlayer(playerId);
        fullMapVisionPlayers.add(playerId);
        refreshExploration();
    }

    public MatchPlayer requirePlayer(OwnerId playerId) {
        MatchPlayer player = players.get(Objects.requireNonNull(playerId, "playerId"));
        if (player == null) throw new IllegalArgumentException("player is not part of this match");
        return player;
    }

    public boolean containsPlayer(OwnerId playerId) {
        return playerId != null && players.containsKey(playerId);
    }

    public void requireActivePlayer(OwnerId playerId) {
        if (!activePlayerId().equals(Objects.requireNonNull(playerId, "playerId"))) {
            throw new IllegalStateException("player is not active");
        }
    }

    public MatchId id() {
        return id;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public String lobbyId() {
        return lobbyId;
    }

    public String mapId() {
        return mapId;
    }

    public GameMap gameMap() {
        return gameMap;
    }

    public List<MatchPlayer> players() {
        return Collections.unmodifiableList(new ArrayList<>(players.values()));
    }

    public List<OwnerId> turnOrder() {
        return turnOrder;
    }

    public OwnerId activePlayerId() {
        return turnOrder.get(activePlayerIndex);
    }

    public Optional<OwnerId> territoryOwner(MapPosition position) {
        return Optional.ofNullable(territoryOwners.get(Objects.requireNonNull(position, "position")));
    }

    public Map<MapPosition, OwnerId> territoryOwners() {
        return Collections.unmodifiableMap(territoryOwners);
    }

    public int round() {
        return round;
    }

    public long revision() {
        return revision;
    }

    private PlayerDiplomacy diplomacy() {
        return Objects.requireNonNull(diplomacy, "diplomacy");
    }

    private PlayerTradeLedger trades() {
        return Objects.requireNonNull(trades, "trades");
    }

    private Treasury treasury(OwnerId playerId) {
        return requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
    }

    private void cancelTradesBetween(OwnerId first, OwnerId second) {
        for (PlayerTradeOffer offer : trades().offersBetween(first, second)) releaseAndRemove(offer);
    }

    private void releaseAndRemove(PlayerTradeOffer offer) {
        if (!treasury(offer.requesterId()).releaseReservation(offer.offeredResources())) {
            throw new IllegalStateException("reserved trade resources became unavailable");
        }
        trades().remove(offer);
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (diplomacy == null) diplomacy = new PlayerDiplomacy(turnOrder);
        if (trades == null) trades = new PlayerTradeLedger(turnOrder);
        if (status == null) status = MatchStatus.ACTIVE;
        if (eliminatedPlayers == null) eliminatedPlayers = new LinkedHashSet<>();
        if (fullMapVisionPlayers == null) fullMapVisionPlayers = new LinkedHashSet<>();
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}

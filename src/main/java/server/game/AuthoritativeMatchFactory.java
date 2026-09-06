package server.game;

import model.buildings.TownHall;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.units.Unit;
import model.units.UnitType;
import server.lobby.LobbyMemberSnapshot;
import server.lobby.LobbySnapshot;
import server.map.MapSpawn;
import server.map.PreparedMultiplayerMap;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public final class AuthoritativeMatchFactory {
    private static final int INITIAL_STORAGE_CAPACITY = 100;
    private static final int INITIAL_UNIT_CAPACITY = 10;
    private static final List<UnitType> STARTING_UNITS = List.of(
            UnitType.BUILDER,
            UnitType.BUILDER,
            UnitType.WORKER,
            UnitType.WORKER,
            UnitType.EXPLORER
    );

    private final Clock clock;
    private final Supplier<MatchId> identifiers;

    public AuthoritativeMatchFactory() {
        this(Clock.systemUTC(), MatchId::create);
    }

    public AuthoritativeMatchFactory(Clock clock, Supplier<MatchId> identifiers) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public AuthoritativeMatchState create(LobbySnapshot lobby, PreparedMultiplayerMap preparedMap) {
        Objects.requireNonNull(lobby, "lobby");
        Objects.requireNonNull(preparedMap, "preparedMap");
        if (lobby.members().size() != preparedMap.spawns().size()) {
            throw new IllegalArgumentException("lobby player count and map spawn count differ");
        }
        String selectedMapId = lobby.selectedMapId().orElseThrow(
                () -> new IllegalArgumentException("started lobby requires a selected map"));
        if (!selectedMapId.equals(preparedMap.mapId())) {
            throw new IllegalArgumentException("lobby and prepared map identifiers differ");
        }
        GameMap map = preparedMap.gameMap();
        List<MatchPlayer> players = new ArrayList<>();
        LinkedHashMap<MapPosition, OwnerId> territories = new LinkedHashMap<>();
        long baseSeed = stableSeed(lobby.id().toString(), selectedMapId);
        for (int index = 0; index < lobby.members().size(); index++) {
            LobbyMemberSnapshot member = lobby.members().get(index);
            MapSpawn spawn = preparedMap.spawns().get(index);
            players.add(createPlayer(map, member, spawn, baseSeed + index));
            claimStartingTerritory(map, spawn, member.playerId(), territories);
        }
        return new AuthoritativeMatchState(
                Objects.requireNonNull(identifiers.get(), "generated match identifier"),
                clock.instant(),
                lobby.id().toString(),
                selectedMapId,
                map,
                players,
                territories
        );
    }

    private static MatchPlayer createPlayer(
            GameMap map,
            LobbyMemberSnapshot member,
            MapSpawn spawn,
            long seed
    ) {
        OwnerId ownerId = member.playerId();
        Hex center = map.getHex(spawn.row(), spawn.column());
        TownHall townHall = new TownHall(ownerId, INITIAL_STORAGE_CAPACITY, INITIAL_UNIT_CAPACITY);
        if (!townHall.placeOn(center)) throw new IllegalStateException("could not place starting Town Hall");
        townHall.getTreasury().addResource(ResourceType.FOOD, 50);
        townHall.getTreasury().addResource(ResourceType.WOOD, 50);
        townHall.getTreasury().addResource(ResourceType.STONE, 20);
        List<Hex> neighbors = HexUtils.getNeighbors(spawn.row(), spawn.column(), map.getGrid());
        if (neighbors.size() < STARTING_UNITS.size()) {
            throw new IllegalStateException("starting area cannot hold all initial units");
        }
        List<Unit> units = new ArrayList<>();
        for (int index = 0; index < STARTING_UNITS.size(); index++) {
            Unit unit = STARTING_UNITS.get(index).create(ownerId, null);
            if (!unit.placeAt(neighbors.get(index))) {
                throw new IllegalStateException("could not place starting unit " + STARTING_UNITS.get(index));
            }
            units.add(unit);
        }
        GameState playerState = new GameState(map, ownerId, new DeterministicRandom(seed), townHall, units);
        return new MatchPlayer(ownerId, member.username(), member.joinedAt(), playerState);
    }

    private static void claimStartingTerritory(
            GameMap map,
            MapSpawn spawn,
            OwnerId ownerId,
            Map<MapPosition, OwnerId> territories
    ) {
        for (Hex hex : HexUtils.getHexesInRadius(spawn.row(), spawn.column(), 1, map.getGrid())) {
            MapPosition position = new MapPosition(hex.getRow(), hex.getCol());
            if (territories.putIfAbsent(position, ownerId) != null) {
                throw new IllegalStateException("starting territories overlap");
            }
        }
    }

    private static long stableSeed(String lobbyId, String mapId) {
        UUID value = UUID.nameUUIDFromBytes((lobbyId + ':' + mapId).getBytes(StandardCharsets.UTF_8));
        return value.getMostSignificantBits() ^ value.getLeastSignificantBits();
    }
}

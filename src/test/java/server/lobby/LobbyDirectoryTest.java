package server.lobby;

import model.entity.OwnerId;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyDirectoryTest {
    private static final Instant NOW = Instant.parse("2026-09-04T12:00:00Z");
    private static final String FIRST_MAP = "BALANCED_PANGAEA";
    private static final String SECOND_MAP = "TWIN_CONTINENTS";

    @Test
    void hostMapReadyAndStartRulesFormOneAuthoritativeLifecycle() {
        LobbyDirectory directory = directory(2, 4);
        OwnerId host = OwnerId.create();
        OwnerId guest = OwnerId.create();
        LobbyChange created = directory.create(host, "Host");
        LobbyId lobbyId = created.lobbyId();
        LobbyChange joined = directory.join(lobbyId, guest, "Guest");

        assertEquals(host, joined.snapshot().orElseThrow().hostPlayerId());
        assertCode(LobbyErrorCode.HOST_ONLY,
                () -> directory.selectMap(lobbyId, guest, FIRST_MAP));

        LobbyChange selected = directory.selectMap(lobbyId, host, FIRST_MAP);
        directory.setReady(lobbyId, host, true);
        directory.setReady(lobbyId, guest, true);
        LobbyChange changedMap = directory.selectMap(lobbyId, host, SECOND_MAP);

        assertEquals(3, selected.revision());
        assertTrue(changedMap.snapshot().orElseThrow().members().stream()
                .noneMatch(LobbyMemberSnapshot::ready));
        directory.setReady(lobbyId, host, true);
        directory.setReady(lobbyId, guest, true);
        LobbyChange started = directory.start(lobbyId, host);

        assertEquals(LobbyStatus.STARTED, started.snapshot().orElseThrow().status());
        assertEquals(SECOND_MAP, started.snapshot().orElseThrow().selectedMapId().orElseThrow());
        assertCode(LobbyErrorCode.LOBBY_ALREADY_STARTED,
                () -> directory.setReady(lobbyId, host, false));
    }

    @Test
    void startReportsEveryMissingPreconditionPrecisely() {
        LobbyDirectory directory = directory(2, 4);
        OwnerId host = OwnerId.create();
        OwnerId guest = OwnerId.create();
        LobbyId lobbyId = directory.create(host, "Host").lobbyId();

        assertCode(LobbyErrorCode.MAP_NOT_SELECTED, () -> directory.start(lobbyId, host));
        assertCode(LobbyErrorCode.MAP_NOT_AVAILABLE,
                () -> directory.selectMap(lobbyId, host, "UNKNOWN_MAP"));
        directory.selectMap(lobbyId, host, FIRST_MAP);
        directory.setReady(lobbyId, host, true);
        assertCode(LobbyErrorCode.NOT_ENOUGH_PLAYERS, () -> directory.start(lobbyId, host));
        directory.join(lobbyId, guest, "Guest");
        assertCode(LobbyErrorCode.PLAYERS_NOT_READY, () -> directory.start(lobbyId, host));
        directory.setReady(lobbyId, guest, true);
        assertCode(LobbyErrorCode.HOST_ONLY, () -> directory.start(lobbyId, guest));
        assertEquals("LOBBY_STARTED", directory.start(lobbyId, host).resultCode());
    }

    @Test
    void leavingTransfersHostAndTheLastDepartureDestroysTheLobby() {
        LobbyDirectory directory = directory(2, 4);
        OwnerId host = OwnerId.create();
        OwnerId guest = OwnerId.create();
        LobbyId lobbyId = directory.create(host, "Host").lobbyId();
        directory.join(lobbyId, guest, "Guest");

        LobbyChange hostLeft = directory.leave(lobbyId, host);

        assertEquals(guest, hostLeft.snapshot().orElseThrow().hostPlayerId());
        assertTrue(directory.lobbyOf(host).isEmpty());
        LobbyChange guestLeft = directory.leave(lobbyId, guest);
        assertTrue(guestLeft.snapshot().isEmpty());
        assertEquals(0, directory.lobbyCount());
        assertTrue(directory.snapshot(lobbyId).isEmpty());
    }

    @Test
    void membershipCapacityAndUsernamesRemainConsistentUnderConcurrency() throws Exception {
        LobbyDirectory directory = directory(2, 2);
        LobbyId lobbyId = directory.create(OwnerId.create(), "Host").lobbyId();
        OwnerId first = OwnerId.create();
        OwnerId second = OwnerId.create();
        Callable<String> firstJoin = () -> joinCode(directory, lobbyId, first, "First");
        Callable<String> secondJoin = () -> joinCode(directory, lobbyId, second, "Second");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> futures = List.of(executor.submit(firstJoin), executor.submit(secondJoin));
            List<String> results = List.of(futures.get(0).get(), futures.get(1).get());

            assertEquals(1, results.stream().filter("LOBBY_JOINED"::equals).count());
            assertEquals(1, results.stream().filter(LobbyErrorCode.LOBBY_FULL.name()::equals).count());
            assertEquals(2, directory.snapshot(lobbyId).orElseThrow().members().size());
        } finally {
            executor.shutdownNow();
        }

        LobbyDirectory usernames = directory(2, 4);
        OwnerId host = OwnerId.create();
        LobbyId usernameLobby = usernames.create(host, "Artemis").lobbyId();
        assertCode(LobbyErrorCode.USERNAME_TAKEN,
                () -> usernames.join(usernameLobby, OwnerId.create(), "ARTEMIS"));
        assertCode(LobbyErrorCode.ALREADY_IN_LOBBY,
                () -> usernames.create(host, "Different"));
    }

    @Test
    void onePlayerCannotJoinTwoLobbiesThroughConcurrentRequests() throws Exception {
        LobbyDirectory directory = directory(2, 4);
        LobbyId firstLobby = directory.create(OwnerId.create(), "FirstHost").lobbyId();
        LobbyId secondLobby = directory.create(OwnerId.create(), "SecondHost").lobbyId();
        OwnerId player = OwnerId.create();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(
                    () -> joinCode(directory, firstLobby, player, "Traveler"));
            Future<String> second = executor.submit(
                    () -> joinCode(directory, secondLobby, player, "Traveler"));
            List<String> results = List.of(first.get(), second.get());

            assertEquals(1, results.stream().filter("LOBBY_JOINED"::equals).count());
            assertEquals(1, results.stream()
                    .filter(LobbyErrorCode.ALREADY_IN_LOBBY.name()::equals).count());
            assertTrue(Set.of(firstLobby, secondLobby).contains(directory.lobbyOf(player).orElseThrow()));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void lobbyCatalogIsBoundedSoConnectionMetadataAlwaysFitsTheProtocol() {
        Set<String> excessiveCatalog = java.util.stream.IntStream.range(0, 33)
                .mapToObj(index -> "MAP_" + index).collect(java.util.stream.Collectors.toSet());

        assertThrows(IllegalArgumentException.class,
                () -> new LobbyConfiguration(2, 4, excessiveCatalog));
    }

    private static LobbyDirectory directory(int minimumPlayers, int maximumPlayers) {
        LobbyConfiguration configuration = new LobbyConfiguration(minimumPlayers, maximumPlayers,
                Set.of(FIRST_MAP, SECOND_MAP, "ISLAND_CHAINS"));
        return new LobbyDirectory(configuration, Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID);
    }

    private static String joinCode(
            LobbyDirectory directory,
            LobbyId lobbyId,
            OwnerId playerId,
            String username
    ) {
        try {
            return directory.join(lobbyId, playerId, username).resultCode();
        } catch (LobbyException exception) {
            return exception.code().name();
        }
    }

    private static void assertCode(LobbyErrorCode code, Runnable operation) {
        LobbyException exception = assertThrows(LobbyException.class, operation::run);
        assertEquals(code, exception.code());
        assertFalse(exception.getMessage().isBlank());
    }
}

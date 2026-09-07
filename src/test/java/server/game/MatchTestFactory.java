package server.game;

import model.entity.OwnerId;
import server.lobby.LobbyId;
import server.lobby.LobbyMemberSnapshot;
import server.lobby.LobbySnapshot;
import server.lobby.LobbyStatus;
import server.map.MultiplayerMapCatalog;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class MatchTestFactory {
    static final Instant NOW = Instant.parse("2026-09-06T12:00:00Z");
    static final String MAP_ID = "BALANCED_PANGAEA";

    private MatchTestFactory() {
    }

    static Fixture create(int playerCount) {
        List<OwnerId> playerIds = new ArrayList<>();
        List<LobbyMemberSnapshot> members = new ArrayList<>();
        for (int index = 0; index < playerCount; index++) {
            OwnerId playerId = new OwnerId(UUID.nameUUIDFromBytes(("player-" + index).getBytes()));
            playerIds.add(playerId);
            members.add(new LobbyMemberSnapshot(playerId, "Player " + (index + 1), NOW.plusSeconds(index),
                    true, index == 0));
        }
        LobbySnapshot lobby = new LobbySnapshot(
                new LobbyId(UUID.nameUUIDFromBytes("lobby".getBytes())), NOW, 7,
                LobbyStatus.STARTED, playerIds.get(0), Optional.of(MAP_ID), members);
        MultiplayerMapCatalog maps = MultiplayerMapCatalog.standard();
        AuthoritativeMatchFactory factory = new AuthoritativeMatchFactory(
                Clock.fixed(NOW, ZoneOffset.UTC),
                () -> new MatchId(UUID.nameUUIDFromBytes("match".getBytes())));
        return new Fixture(factory.create(lobby, maps.prepare(MAP_ID, playerCount)), lobby, playerIds);
    }

    record Fixture(AuthoritativeMatchState state, LobbySnapshot lobby, List<OwnerId> playerIds) {
    }
}

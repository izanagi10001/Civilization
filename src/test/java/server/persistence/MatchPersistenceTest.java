package server.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import server.game.AuthoritativeMatchState;
import server.game.MatchId;
import server.game.MatchTestAccess;

import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchPersistenceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void codecRestoresEntityIdentitySharedMapTurnAndRandomStateExactly() {
        AuthoritativeMatchState original = MatchTestAccess.twoPlayerMatch();
        original.requirePlayer(original.activePlayerId()).gameState().getRandomSource().nextLong();
        original.endTurn(original.activePlayerId());
        MatchSaveCodec codec = new MatchSaveCodec();

        MatchSaveData save = codec.encode(original, original.revision());
        AuthoritativeMatchState restored = codec.decode(save);

        assertEquals(original.id(), restored.id());
        assertEquals(original.createdAt(), restored.createdAt());
        assertEquals(original.revision(), restored.revision());
        assertEquals(original.round(), restored.round());
        assertEquals(original.activePlayerId(), restored.activePlayerId());
        assertEquals(original.players().get(0).gameState().getId(),
                restored.players().get(0).gameState().getId());
        assertEquals(original.players().get(0).gameState().getRandomSource().nextLong(),
                restored.players().get(0).gameState().getRandomSource().nextLong());
        assertTrue(restored.players().stream().allMatch(player ->
                player.gameState().getGameMap() == restored.gameMap()));
    }

    @Test
    void fileStoreReplacesAtomicallyAndNeverOverwritesNewerRevision() {
        FileMatchSaveStore store = new FileMatchSaveStore(temporaryDirectory.resolve("online"));
        MatchId id = MatchId.create();
        MatchSaveData first = new MatchSaveData(id, 1, new byte[]{1, 2});
        MatchSaveData newer = new MatchSaveData(id, 3, new byte[]{3, 4, 5});
        MatchSaveData stale = new MatchSaveData(id, 2, new byte[]{9});

        store.save(first);
        store.save(newer);
        store.save(stale);
        MatchSaveData loaded = store.load(id).orElseThrow();

        assertEquals(3, loaded.revision());
        assertArrayEquals(new byte[]{3, 4, 5}, loaded.payload());
        byte[] escaped = loaded.payload();
        Arrays.fill(escaped, (byte) 0);
        assertArrayEquals(new byte[]{3, 4, 5}, store.load(id).orElseThrow().payload());
    }
}

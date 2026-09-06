package server.persistence;

import server.game.MatchId;

import java.util.Optional;

public interface MatchSaveStore {
    void save(MatchSaveData data);

    Optional<MatchSaveData> load(MatchId matchId);

    static MatchSaveStore inMemory() {
        return new InMemoryMatchSaveStore();
    }
}

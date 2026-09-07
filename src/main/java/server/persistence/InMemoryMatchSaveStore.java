package server.persistence;

import server.game.MatchId;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryMatchSaveStore implements MatchSaveStore {
    private final ConcurrentHashMap<MatchId, MatchSaveData> saves = new ConcurrentHashMap<>();

    @Override
    public void save(MatchSaveData data) {
        MatchSaveData next = Objects.requireNonNull(data, "data");
        saves.compute(next.matchId(), (id, current) ->
                current == null || next.revision() > current.revision() ? next : current);
    }

    @Override
    public Optional<MatchSaveData> load(MatchId matchId) {
        return Optional.ofNullable(saves.get(Objects.requireNonNull(matchId, "matchId")));
    }
}

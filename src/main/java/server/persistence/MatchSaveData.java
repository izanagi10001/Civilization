package server.persistence;

import server.game.MatchId;

import java.util.Arrays;
import java.util.Objects;

public record MatchSaveData(MatchId matchId, long revision, byte[] payload) {
    public MatchSaveData {
        Objects.requireNonNull(matchId, "matchId");
        if (revision < 1) throw new IllegalArgumentException("revision must be positive");
        payload = Arrays.copyOf(Objects.requireNonNull(payload, "payload"), payload.length);
        if (payload.length == 0) throw new IllegalArgumentException("payload cannot be empty");
    }

    @Override
    public byte[] payload() {
        return Arrays.copyOf(payload, payload.length);
    }
}

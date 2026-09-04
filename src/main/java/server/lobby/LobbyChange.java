package server.lobby;

import model.entity.OwnerId;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public record LobbyChange(
        LobbyId lobbyId,
        long revision,
        String resultCode,
        boolean stateChanged,
        Optional<LobbySnapshot> snapshot,
        List<OwnerId> recipients
) {
    private static final Pattern TOKEN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");

    public LobbyChange {
        Objects.requireNonNull(lobbyId, "lobbyId");
        if (revision < 1) throw new IllegalArgumentException("revision must be positive");
        resultCode = Objects.requireNonNull(resultCode, "resultCode").trim();
        if (!TOKEN.matcher(resultCode).matches()) {
            throw new IllegalArgumentException("resultCode must be an uppercase protocol token");
        }
        snapshot = Objects.requireNonNull(snapshot, "snapshot");
        recipients = List.copyOf(Objects.requireNonNull(recipients, "recipients"));
    }
}

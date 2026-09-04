package server.lobby;

import server.concurrent.DispatchReport;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public record LobbyExecution(
        boolean accepted,
        String code,
        long revision,
        Optional<LobbySnapshot> snapshot,
        DispatchReport dispatchReport
) {
    private static final Pattern TOKEN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");

    public LobbyExecution {
        code = Objects.requireNonNull(code, "code").trim();
        if (!TOKEN.matcher(code).matches()) {
            throw new IllegalArgumentException("code must be an uppercase protocol token");
        }
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        snapshot = Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(dispatchReport, "dispatchReport");
    }
}

package server.concurrent;

import java.util.Objects;

public record CommandExecution<R>(
        long revision,
        boolean stateChanged,
        R result,
        DispatchReport dispatchReport
) {
    public CommandExecution {
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        Objects.requireNonNull(dispatchReport, "dispatchReport");
    }
}

package server.concurrent;

import java.util.List;
import java.util.Objects;

public record PreparedMatchResult<R, O>(boolean stateChanged, R result, List<O> outboundMessages) {
    public PreparedMatchResult {
        outboundMessages = List.copyOf(Objects.requireNonNull(outboundMessages, "outboundMessages"));
    }

    public static <R, O> PreparedMatchResult<R, O> changed(R result, List<O> outboundMessages) {
        return new PreparedMatchResult<>(true, result, outboundMessages);
    }

    public static <R, O> PreparedMatchResult<R, O> unchanged(R result, List<O> outboundMessages) {
        return new PreparedMatchResult<>(false, result, outboundMessages);
    }
}

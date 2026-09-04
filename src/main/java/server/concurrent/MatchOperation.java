package server.concurrent;

@FunctionalInterface
public interface MatchOperation<S, R, O> {
    PreparedMatchResult<R, O> apply(S state, long currentRevision);
}

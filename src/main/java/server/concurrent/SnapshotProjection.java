package server.concurrent;

@FunctionalInterface
public interface SnapshotProjection<S, V> {
    V create(S state, long currentRevision);
}

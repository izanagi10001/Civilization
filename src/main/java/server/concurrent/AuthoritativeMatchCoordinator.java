package server.concurrent;

import java.util.List;
import java.util.Objects;

public final class AuthoritativeMatchCoordinator<S, O> {
    private final Object stateMonitor = new Object();
    private final S state;
    private final PostCommitDispatcher<O> dispatcher;
    private long revision;

    public AuthoritativeMatchCoordinator(S state, PostCommitDispatcher<O> dispatcher) {
        this(state, 0, dispatcher);
    }

    public AuthoritativeMatchCoordinator(S state, long initialRevision, PostCommitDispatcher<O> dispatcher) {
        this.state = Objects.requireNonNull(state, "state");
        if (initialRevision < 0) throw new IllegalArgumentException("initialRevision cannot be negative");
        revision = initialRevision;
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
    }

    public <R> CommandExecution<R> execute(MatchOperation<S, R, O> operation) {
        Objects.requireNonNull(operation, "operation");
        PreparedMatchResult<R, O> prepared;
        long committedRevision;
        synchronized (stateMonitor) {
            if (revision == Long.MAX_VALUE) throw new IllegalStateException("match revision is exhausted");
            prepared = Objects.requireNonNull(operation.apply(state, revision), "operation result");
            if (prepared.stateChanged()) revision = Math.incrementExact(revision);
            committedRevision = revision;
        }
        DispatchReport report = dispatch(prepared.outboundMessages());
        return new CommandExecution<>(committedRevision, prepared.stateChanged(), prepared.result(), report);
    }

    public <V> VersionedSnapshot<V> snapshot(SnapshotProjection<S, V> projection) {
        Objects.requireNonNull(projection, "projection");
        synchronized (stateMonitor) {
            return new VersionedSnapshot<>(revision,
                    Objects.requireNonNull(projection.create(state, revision), "snapshot"));
        }
    }

    public long currentRevision() {
        synchronized (stateMonitor) {
            return revision;
        }
    }

    private DispatchReport dispatch(List<O> outboundMessages) {
        if (outboundMessages.isEmpty()) return DispatchReport.complete(0);
        try {
            DispatchReport report = Objects.requireNonNull(dispatcher.dispatch(outboundMessages),
                    "dispatch report");
            if (report.attempted() != outboundMessages.size()) {
                return DispatchReport.failed(outboundMessages.size(),
                        "Dispatcher reported an incorrect attempted-message count");
            }
            return report;
        } catch (RuntimeException exception) {
            String message = Objects.requireNonNullElse(exception.getMessage(), "no detail");
            return DispatchReport.failed(outboundMessages.size(),
                    exception.getClass().getSimpleName() + ": " + message);
        }
    }
}

package server.concurrent;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthoritativeMatchCoordinatorTest {
    @Test
    void concurrentMutationsNeverLoseStateOrRevisionUpdates() throws Exception {
        int workerCount = 8;
        int changesPerWorker = 250;
        MutableCounter state = new MutableCounter();
        AuthoritativeMatchCoordinator<MutableCounter, String> coordinator =
                new AuthoritativeMatchCoordinator<>(state, successfulDispatcher());
        Set<Long> committedRevisions = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(workerCount);
        try {
            List<Future<?>> tasks = new java.util.ArrayList<>();
            for (int worker = 0; worker < workerCount; worker++) {
                tasks.add(workers.submit(() -> {
                    await(start);
                    for (int index = 0; index < changesPerWorker; index++) {
                        CommandExecution<Integer> execution = coordinator.execute((current, revision) -> {
                            current.value++;
                            return PreparedMatchResult.changed(current.value, List.of());
                        });
                        committedRevisions.add(execution.revision());
                    }
                }));
            }
            start.countDown();
            for (Future<?> task : tasks) task.get(5, TimeUnit.SECONDS);
        } finally {
            workers.shutdownNow();
        }

        int expected = workerCount * changesPerWorker;
        VersionedSnapshot<Integer> snapshot = coordinator.snapshot((current, revision) -> current.value);
        assertEquals(expected, snapshot.value());
        assertEquals(expected, snapshot.revision());
        assertEquals(expected, committedRevisions.size());
    }

    @Test
    void snapshotsNeverObserveAPartiallyAppliedMutation() throws Exception {
        PairedState state = new PairedState();
        AuthoritativeMatchCoordinator<PairedState, String> coordinator =
                new AuthoritativeMatchCoordinator<>(state, successfulDispatcher());
        ExecutorService workers = Executors.newFixedThreadPool(5);
        try {
            Future<?> writer = workers.submit(() -> {
                for (int index = 0; index < 1_000; index++) {
                    coordinator.execute((current, revision) -> {
                        current.left++;
                        Thread.yield();
                        current.right++;
                        return PreparedMatchResult.changed(current.left, List.of());
                    });
                }
            });
            List<Future<?>> readers = new java.util.ArrayList<>();
            for (int readerIndex = 0; readerIndex < 4; readerIndex++) {
                readers.add(workers.submit(() -> {
                    for (int index = 0; index < 1_000; index++) {
                        Pair snapshot = coordinator.snapshot(
                                (current, revision) -> new Pair(current.left, current.right)).value();
                        assertEquals(snapshot.left(), snapshot.right());
                    }
                }));
            }
            writer.get(5, TimeUnit.SECONDS);
            for (Future<?> reader : readers) reader.get(5, TimeUnit.SECONDS);
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    void blockedDispatcherNeverHoldsTheStateMonitor() throws Exception {
        MutableCounter state = new MutableCounter();
        CountDownLatch dispatchEntered = new CountDownLatch(1);
        CountDownLatch releaseDispatch = new CountDownLatch(1);
        PostCommitDispatcher<String> blockingDispatcher = messages -> {
            dispatchEntered.countDown();
            if (!await(releaseDispatch)) return DispatchReport.failed(messages.size(), "interrupted");
            return DispatchReport.complete(messages.size());
        };
        AuthoritativeMatchCoordinator<MutableCounter, String> coordinator =
                new AuthoritativeMatchCoordinator<>(state, blockingDispatcher);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<CommandExecution<Integer>> command = workers.submit(() -> coordinator.execute((current, revision) -> {
                current.value++;
                return PreparedMatchResult.changed(current.value, List.of("slow-client-message"));
            }));
            assertTrue(dispatchEntered.await(2, TimeUnit.SECONDS));

            Future<VersionedSnapshot<Integer>> snapshot = workers.submit(
                    () -> coordinator.snapshot((current, revision) -> current.value));
            assertEquals(1, snapshot.get(1, TimeUnit.SECONDS).value());

            releaseDispatch.countDown();
            assertTrue(command.get(2, TimeUnit.SECONDS).dispatchReport().successful());
        } finally {
            releaseDispatch.countDown();
            workers.shutdownNow();
        }
    }

    @Test
    void dispatcherFailureDoesNotRollbackCommittedState() {
        MutableCounter state = new MutableCounter();
        AuthoritativeMatchCoordinator<MutableCounter, String> coordinator =
                new AuthoritativeMatchCoordinator<>(state, messages -> {
                    throw new IllegalStateException("client disconnected");
                });

        CommandExecution<Integer> execution = coordinator.execute((current, revision) -> {
            current.value++;
            return PreparedMatchResult.changed(current.value, List.of("snapshot"));
        });

        assertEquals(1, execution.revision());
        assertTrue(execution.stateChanged());
        assertFalse(execution.dispatchReport().successful());
        assertTrue(execution.dispatchReport().failures().get(0).contains("client disconnected"));
        assertEquals(1, coordinator.snapshot((current, revision) -> current.value).value());
    }

    @Test
    void rejectedCommandCanDispatchAnErrorWithoutChangingRevision() {
        MutableCounter state = new MutableCounter();
        AuthoritativeMatchCoordinator<MutableCounter, String> coordinator =
                new AuthoritativeMatchCoordinator<>(state, 14, successfulDispatcher());

        CommandExecution<String> execution = coordinator.execute((current, revision) ->
                PreparedMatchResult.unchanged("NOT_ACTIVE_PLAYER", List.of("error-response")));

        assertEquals(14, execution.revision());
        assertFalse(execution.stateChanged());
        assertEquals("NOT_ACTIVE_PLAYER", execution.result());
        assertTrue(execution.dispatchReport().successful());
        assertEquals(14, coordinator.currentRevision());
        assertEquals(0, state.value);
    }

    private static PostCommitDispatcher<String> successfulDispatcher() {
        return messages -> DispatchReport.complete(messages.size());
    }

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static final class MutableCounter {
        private int value;
    }

    private static final class PairedState {
        private int left;
        private int right;
    }

    private record Pair(int left, int right) {
    }
}

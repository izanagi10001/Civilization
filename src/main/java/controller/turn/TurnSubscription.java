package controller.turn;

@FunctionalInterface
public interface TurnSubscription extends AutoCloseable {
    void unsubscribe();

    @Override
    default void close() {
        unsubscribe();
    }
}

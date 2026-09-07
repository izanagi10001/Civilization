package client.network;

@FunctionalInterface
public interface ClientEventSubscription extends AutoCloseable {
    @Override
    void close();
}

package client.state;

import protocol.message.StateUpdateBroadcast;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class ClientStateStore {
    private final AtomicReference<ClientState> current = new AtomicReference<>();

    public Optional<ClientState> current() {
        return Optional.ofNullable(current.get());
    }

    public boolean apply(StateUpdateBroadcast update) {
        return apply(ClientState.from(Objects.requireNonNull(update, "update")));
    }

    public boolean apply(ClientState candidate) {
        ClientState next = Objects.requireNonNull(candidate, "candidate");
        while (true) {
            ClientState existing = current.get();
            if (existing != null && next.revision() <= existing.revision()) return false;
            if (current.compareAndSet(existing, next)) return true;
        }
    }

    public void clear() {
        current.set(null);
    }
}

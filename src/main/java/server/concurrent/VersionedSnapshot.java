package server.concurrent;

import java.util.Objects;

public record VersionedSnapshot<V>(long revision, V value) {
    public VersionedSnapshot {
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        Objects.requireNonNull(value, "value");
    }
}

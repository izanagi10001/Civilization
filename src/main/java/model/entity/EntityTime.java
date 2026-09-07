package model.entity;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public final class EntityTime {
    public static final Instant LEGACY_CREATION_TIME = Instant.EPOCH;

    private EntityTime() {
    }

    public static Instant now() {
        return Clock.systemUTC().instant();
    }

    public static Instant restore(Instant createdAt) {
        return Objects.requireNonNullElse(createdAt, LEGACY_CREATION_TIME);
    }
}

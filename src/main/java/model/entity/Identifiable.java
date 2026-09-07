package model.entity;

import java.time.Instant;

public interface Identifiable {
    EntityId getId();

    Instant getCreatedAt();
}

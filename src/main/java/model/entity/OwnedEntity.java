package model.entity;

public interface OwnedEntity extends Identifiable {
    OwnerId getOwnerId();

    default boolean isOwnedBy(OwnerId ownerId) {
        return getOwnerId().equals(ownerId);
    }
}

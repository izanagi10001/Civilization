package util.save;

import model.save.SaveMetadata;
import model.save.SaveSlot;

import java.util.Objects;
import java.util.Optional;

public record SaveSlotInfo(
        SaveSlot slot,
        SaveSlotStatus status,
        SaveMetadata metadata,
        String message,
        boolean backupAvailable
) {
    public SaveSlotInfo {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(status, "status");
        message = message == null ? "" : message;
    }

    public Optional<SaveMetadata> getMetadata() {
        return Optional.ofNullable(metadata);
    }

    public boolean canLoad() {
        return status == SaveSlotStatus.AVAILABLE;
    }
}

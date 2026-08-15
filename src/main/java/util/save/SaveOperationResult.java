package util.save;

import model.save.SaveMetadata;

import java.util.Optional;

public record SaveOperationResult(boolean successful, String message, SaveMetadata metadata) {
    public SaveOperationResult {
        message = message == null ? "" : message;
    }

    public Optional<SaveMetadata> getMetadata() {
        return Optional.ofNullable(metadata);
    }

    public static SaveOperationResult success(SaveMetadata metadata) {
        return new SaveOperationResult(true, "Game saved successfully", metadata);
    }

    public static SaveOperationResult failure(String message) {
        return new SaveOperationResult(false, message, null);
    }
}

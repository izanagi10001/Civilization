package controller.tribe;

public record TribeInteractionResult(boolean successful, String message) {
    public static TribeInteractionResult success(String message) {
        return new TribeInteractionResult(true, message);
    }

    public static TribeInteractionResult rejected(String message) {
        return new TribeInteractionResult(false, message);
    }
}

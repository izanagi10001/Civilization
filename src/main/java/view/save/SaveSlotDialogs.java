package view.save;

import model.game.GameState;
import model.save.SaveMetadata;
import model.save.SaveSlot;
import util.GameSaveManager;
import util.save.LoadOperationResult;
import util.save.SaveOperationResult;
import util.save.SaveSlotInfo;
import util.save.SaveSlotStatus;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public final class SaveSlotDialogs {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private SaveSlotDialogs() {
    }

    public static boolean saveGame(Component parent, GameSaveManager manager, GameState state) {
        List<SaveSlotInfo> slots = SaveSlot.manualSlots().stream().map(manager::inspect).toList();
        SlotChoice choice = choose(parent, "Choose a manual save slot", "Save Game", slots);
        if (choice == null) return false;
        SaveSlotInfo info = choice.info();
        if (info.status() != SaveSlotStatus.EMPTY) {
            int confirmation = JOptionPane.showConfirmDialog(
                    parent,
                    "Overwrite " + info.slot().getDisplayName() + "? The current save will be kept as a backup.",
                    "Confirm Overwrite",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (confirmation != JOptionPane.YES_OPTION) return false;
        }
        SaveOperationResult result = manager.save(info.slot(), state);
        JOptionPane.showMessageDialog(
                parent,
                result.successful() ? formatSaved(result) : "Save failed: " + result.message(),
                result.successful() ? "Game Saved" : "Save Failed",
                result.successful() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.ERROR_MESSAGE
        );
        return result.successful();
    }

    public static Optional<GameState> loadGame(Component parent, GameSaveManager manager) {
        while (true) {
            List<SaveSlotInfo> slots = manager.listSlots().stream()
                    .filter(info -> info.status() != SaveSlotStatus.EMPTY || info.backupAvailable())
                    .toList();
            if (slots.isEmpty()) {
                JOptionPane.showMessageDialog(parent, "No save slots are available.", "Load Game",
                        JOptionPane.INFORMATION_MESSAGE);
                return Optional.empty();
            }
            SlotChoice choice = choose(parent, "Choose a save to load", "Load Game", slots);
            if (choice == null) return Optional.empty();
            SaveSlotInfo info = choice.info();
            if (!info.canLoad()) {
                RecoveryChoice recoveryChoice = chooseRecovery(parent, info);
                if (recoveryChoice == RecoveryChoice.CANCEL) return Optional.empty();
                if (recoveryChoice == RecoveryChoice.DELETE) {
                    if (!manager.delete(info.slot())) {
                        JOptionPane.showMessageDialog(parent, "The save could not be deleted.", "Delete Failed",
                                JOptionPane.ERROR_MESSAGE);
                    }
                    continue;
                }
                return showLoadResult(parent, manager.loadBackup(info.slot()));
            }
            LoadOperationResult result = manager.load(info.slot());
            if (!result.successful() && info.backupAvailable()) {
                int recover = JOptionPane.showConfirmDialog(parent,
                        "The primary save failed validation. Load its last healthy backup?",
                        "Load Backup", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (recover == JOptionPane.YES_OPTION) result = manager.loadBackup(info.slot());
            }
            return showLoadResult(parent, result);
        }
    }

    private static Optional<GameState> showLoadResult(Component parent, LoadOperationResult result) {
        if (!result.successful()) {
            JOptionPane.showMessageDialog(parent, "Load failed: " + result.message(), "Load Failed",
                    JOptionPane.ERROR_MESSAGE);
            return Optional.empty();
        }
        if (result.recoveredFromBackup()) {
            JOptionPane.showMessageDialog(parent, "The last healthy backup was loaded.", "Backup Restored",
                    JOptionPane.INFORMATION_MESSAGE);
        }
        return result.getGameState();
    }

    private static RecoveryChoice chooseRecovery(Component parent, SaveSlotInfo info) {
        String problem = info.status() == SaveSlotStatus.INCOMPATIBLE ? "Incompatible save" : "Corrupted save";
        if (info.backupAvailable()) {
            Object[] options = {"Load Healthy Backup", "Delete Slot", "Cancel"};
            int selected = JOptionPane.showOptionDialog(parent,
                    problem + ": " + info.message(), "Save Recovery", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[0]);
            if (selected == 0) return RecoveryChoice.BACKUP;
            if (selected == 1 && confirmDelete(parent, info.slot())) return RecoveryChoice.DELETE;
            return RecoveryChoice.CANCEL;
        }
        Object[] options = {"Delete Slot", "Cancel"};
        int selected = JOptionPane.showOptionDialog(parent,
                problem + ": " + info.message(), "Invalid Save", JOptionPane.DEFAULT_OPTION,
                JOptionPane.ERROR_MESSAGE, null, options, options[1]);
        return selected == 0 && confirmDelete(parent, info.slot())
                ? RecoveryChoice.DELETE : RecoveryChoice.CANCEL;
    }

    private static boolean confirmDelete(Component parent, SaveSlot slot) {
        return JOptionPane.showConfirmDialog(parent,
                "Permanently delete " + slot.getDisplayName() + " and its backup?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private static SlotChoice choose(Component parent, String message, String title, List<SaveSlotInfo> slots) {
        SlotChoice[] choices = slots.stream().map(SlotChoice::new).toArray(SlotChoice[]::new);
        return (SlotChoice) JOptionPane.showInputDialog(parent, message, title, JOptionPane.PLAIN_MESSAGE,
                null, choices, choices.length == 0 ? null : choices[0]);
    }

    private static String formatSaved(SaveOperationResult result) {
        SaveMetadata metadata = result.getMetadata().orElseThrow();
        return metadata.slot().getDisplayName() + " saved at " + DATE_FORMAT.format(metadata.savedAt())
                + "\n" + metadata.summary();
    }

    private record SlotChoice(SaveSlotInfo info) {
        @Override
        public String toString() {
            String prefix = info.slot().getDisplayName() + " — ";
            if (info.status() == SaveSlotStatus.EMPTY) {
                return prefix + (info.backupAvailable() ? "Empty, healthy backup available" : "Empty");
            }
            if (info.status() == SaveSlotStatus.CORRUPTED) return prefix + "CORRUPTED";
            if (info.status() == SaveSlotStatus.INCOMPATIBLE) return prefix + "INCOMPATIBLE";
            SaveMetadata metadata = info.getMetadata().orElseThrow();
            return prefix + metadata.summary() + " · " + DATE_FORMAT.format(metadata.savedAt());
        }
    }

    private enum RecoveryChoice {
        BACKUP,
        DELETE,
        CANCEL
    }
}

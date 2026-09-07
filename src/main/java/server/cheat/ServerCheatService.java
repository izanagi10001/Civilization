package server.cheat;

import model.entity.OwnerId;
import model.resources.ResourceType;
import model.resources.Treasury;
import server.game.AuthoritativeMatchState;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ServerCheatService {
    private static final List<ResourceType> RESOURCES = List.of(
            ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON);

    public Optional<ActionRejection> failure(AuthoritativeMatchState match, OwnerId playerId, String command) {
        if (match.finished() || match.isEliminated(playerId)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Cheats are unavailable after elimination or the end of the match.");
        }
        if (!match.containsPlayer(playerId) || !match.hostPlayerId().equals(playerId)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Only the lobby host can use cheat codes.");
        }
        if (!List.of("/greedisgood", "/marco", "/redbull").contains(normalize(command))) {
            return reject(ActionValidationCode.INVALID_ARGUMENT,
                    "Unknown cheat. Available: /greedisgood, /marco, /redbull");
        }
        return Optional.empty();
    }

    public String execute(AuthoritativeMatchState match, OwnerId playerId, String command) {
        failure(match, playerId, command).ifPresent(rejection -> {
            throw new IllegalStateException(rejection.message());
        });
        String cheat = normalize(command);
        switch (cheat) {
            case "/greedisgood" -> grantResources(match, playerId);
            case "/marco" -> match.grantFullMapVision(playerId);
            case "/redbull" -> match.requirePlayer(playerId).gameState().getActiveUnits()
                    .forEach(unit -> unit.resetActionPoints());
            default -> throw new IllegalStateException("Validated cheat is unavailable");
        }
        return cheat;
    }

    private static void grantResources(AuthoritativeMatchState match, OwnerId playerId) {
        Treasury treasury = match.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
        int requiredCapacity = RESOURCES.stream().mapToInt(type -> {
            var inventory = treasury.getInventory(type);
            return Math.max(0, inventory.getAmount() + 500 - inventory.getMaxCapacity());
        }).max().orElse(0);
        treasury.upgradeAllCapacities(requiredCapacity);
        RESOURCES.forEach(type -> treasury.addResource(type, 500));
    }

    private static String normalize(String command) {
        return command == null ? "" : command.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static Optional<ActionRejection> reject(ActionValidationCode code, String message) {
        return Optional.of(new ActionRejection(code, message, Map.of()));
    }
}

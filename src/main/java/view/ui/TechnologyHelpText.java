package view.ui;

import model.technology.TechnologyType;

import java.util.stream.Collectors;

final class TechnologyHelpText {
    private TechnologyHelpText() {
    }

    static String requirements(TechnologyType type) {
        String prerequisites = type.getPrerequisites().stream().map(TechnologyType::getDisplayName)
                .collect(Collectors.joining(" + "));
        return "Requires Town Hall level " + type.getRequiredTownHallLevel().getNumber()
                + (prerequisites.isEmpty() ? ". No earlier research required." : " + " + prerequisites + ".");
    }

    static String effect(TechnologyType type) {
        return switch (type) {
            case STONE_MINE_TECH -> "Unlocks Stone Mines on Stone deposits.";
            case IRON_MINE_TECH -> "Unlocks Iron Mines on Iron deposits.";
            case SAILING -> "Allows land units to enter Sea; entering Sea spends all remaining AP.";
            case STEEL_TOOLS -> "Stone/Iron Mine production x1.5 per Worker, rounded down.";
            case DEFENSIVE_ARCHITECTURE -> "Town Hall maximum HP: 350; defense: 30.";
        };
    }
}

package view.ui;

import model.buildings.Building;
import model.buildings.BuildingType;
import model.buildings.Farm;
import model.game.GameState;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Unit;

final class FoodHelpText {
    private FoodHelpText() {
    }

    static String describe(GameState state) {
        int upkeep = state.getPlayerUnits().stream().mapToInt(Unit::getFoodUpkeep).sum();
        int food = state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD);
        int wood = state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD);
        StringBuilder message = new StringBuilder("Stored Food: ").append(food)
                .append(" | Unit upkeep: ").append(upkeep).append(" Food/Turn")
                .append("\nStored Wood: ").append(wood)
                .append("\nTown Hall Safeguard: +1 Food and +3 Wood/Turn, including while upgrading.")
                .append("\nHappiness does not reduce Safeguard; temporary disaster shutdowns still apply.")
                .append("\nUnit upkeep is the army/workforce's Food bill, not a Town Hall upgrade cost.")
                .append("\nProduction pays upkeep before surplus above storage capacity is discarded.")
                .append("\nTown Hall's base +1 Food/Turn is not enough for the five starting units.\n\n")
                .append("1. Move a Builder onto a Food hex inside your border. Build Farm (10 Wood).\n")
                .append("2. Move at least one Worker onto that Farm and press Station Worker (1 AP).\n")
                .append("3. A Farm supports two Workers: 4 Food per Worker each Turn, before modifiers.\n")
                .append("   One Worker in Spring plus Town Hall creates +1 stored Food after starting-unit upkeep.\n")
                .append("4. Keep Wood for upkeep: each Farm needs 1 Wood per Turn. Build and staff a Lumber Mill.\n")
                .append("5. Press END TURN. Starvation ends when the full unit Food upkeep is paid.\n")
                .append("Buying Food also helps, but collecting Food alone does not restore AP mid-turn.\n")
                .append("Spring adds 1 to productive Farms; Winter subtracts 1. Happiness and disasters also matter.\n\n")
                .append("Your Farms:\n");
        boolean hasFarm = false;
        for (Hex hex : state.getGameMap().getAllHexes()) {
            Building building = hex.getBuilding();
            if (building instanceof Farm && state.isPlayerOwned(building)) {
                hasFarm = true;
                message.append("  (row ").append(hex.getRow()).append(", col ").append(hex.getCol())
                        .append("): ").append(building.getStationedWorkers().size()).append("/2 Workers, ")
                        .append((int) hex.getResourceCapacity()).append(" Food remaining")
                        .append(building.isOperationalAt(state.getCurrentTurn()) ? "" : ", temporarily disabled")
                        .append('\n');
            }
        }
        if (!hasFarm) message.append("  No Farm built yet.\n");
        state.getGameMap().getAllHexes().stream()
                .filter(Hex::isDiscovered).filter(Hex::isInsideBorder)
                .filter(hex -> hex.getBuilding() == null && hex.getResourceCapacity() > 0)
                .filter(state::isPlayerAllowedToUse).filter(BuildingType.FARM::isPlacementValid)
                .findFirst().ifPresentOrElse(hex -> message.append("Available Farm site: row ")
                                .append(hex.getRow()).append(", col ").append(hex.getCol()).append('.'),
                        () -> message.append("No free Food site inside your border. Staff existing Farms, trade for Food,\n")
                                .append("or explore and claim a Food hex using a trained Border Expander."));
        return message.toString();
    }
}

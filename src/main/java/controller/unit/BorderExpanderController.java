package controller.unit;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.units.BorderExpander;

public final class BorderExpanderController {
    private final GameState state;

    public BorderExpanderController(GameState state) {
        if (state == null) throw new IllegalArgumentException("state");
        this.state = state;
    }

    public BorderExpansionAvailability getExpansionAvailability(BorderExpander expander, int apCost) {
        if (expander == null) return BorderExpansionAvailability.unavailable("Select a Border Expander first.");
        if (apCost <= 0) return BorderExpansionAvailability.unavailable("Action Point cost must be positive.");
        if (!state.isPlayerOwned(expander)) {
            return BorderExpansionAvailability.unavailable("Only your Border Expander can claim territory.");
        }
        Hex center = expander.getCurrentHex();
        if (center == null || !expander.isAlive()) {
            return BorderExpansionAvailability.unavailable("This Border Expander is unavailable.");
        }
        if (!state.isPlayerAllowedToUse(center)) {
            return BorderExpansionAvailability.unavailable("Neutral tribe territory cannot be claimed directly.");
        }
        if (!expander.canExpand(apCost)) {
            return BorderExpansionAvailability.unavailable("Border Expander needs " + apCost + " Action Point.");
        }
        boolean unclaimedHexExists = !center.isInsideBorder()
                || HexUtils.getNeighbors(center.getRow(), center.getCol(), state.getGameMap().getGrid()).stream()
                .anyMatch(neighbor -> !neighbor.isInsideBorder() && state.isPlayerAllowedToUse(neighbor));
        if (!unclaimedHexExists) {
            return BorderExpansionAvailability.unavailable("This area and all adjacent hexes are already claimed.");
        }
        return BorderExpansionAvailability.available("Claim this hex and every eligible adjacent hex.");
    }

    public boolean expandBorder(BorderExpander expander, int apCost) {
        if (!getExpansionAvailability(expander, apCost).available()) return false;
        Hex center = expander.getCurrentHex();
        center.setInsideBorder(true);
        for (Hex neighbor : HexUtils.getNeighbors(center.getRow(), center.getCol(), state.getGameMap().getGrid())) {
            if (state.isPlayerAllowedToUse(neighbor)) neighbor.setInsideBorder(true);
        }
        expander.expand();
        state.removeUnit(expander);
        return true;
    }
}

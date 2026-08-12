package controller.unit;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.units.BorderExpander;

public final class BorderExpanderController {
    private final GameState state;

    public BorderExpanderController(GameState state) {
        this.state = state;
    }

    public boolean expandBorder(BorderExpander expander, int apCost) {
        if (expander == null || expander.getCurrentHex() == null || !expander.canExpand(apCost)) return false;
        Hex center = expander.getCurrentHex();
        center.setInsideBorder(true);
        for (Hex neighbor : HexUtils.getNeighbors(center.getRow(), center.getCol(), state.getGameMap().getGrid())) {
            neighbor.setInsideBorder(true);
        }
        expander.expand();
        state.removeUnit(expander);
        return true;
    }
}

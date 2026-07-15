package controller.unit;

import model.units.BorderExpander;

public class BorderExpanderController {

    public boolean expandBorder(BorderExpander expander, int apCost) {
        if (expander != null && expander.canExpand(apCost)) {
            expander.expand();
            return true;
        }
        return false;
    }
}
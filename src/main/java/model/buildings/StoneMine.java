package model.buildings;

import model.map.Hex;

public class StoneMine extends Improvement {

    private final int WOOD_COST = 3;
    private final int baseProductionRate = 4;

    public StoneMine(Hex toBuildHex, int maxWorkers) {
        super(toBuildHex, maxWorkers);



    }



    public double Producer(boolean hasProfessionalTool) {
        if (!isFunctional) {
            return 0;


        }

        int currentWorkers = stationWorkers.size();
        int totalProduction = currentWorkers * baseProductionRate;

        if (hasProfessionalTool) {
            return totalProduction * 1.5;
        }
        return totalProduction;
    }
}
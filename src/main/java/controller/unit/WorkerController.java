package controller.unit;

import model.buildings.Building;
import model.units.Worker;

public class WorkerController {

    public boolean stationWorker(Worker worker, int apCost) {
        if (worker == null || worker.getCurrentHex() == null || apCost <= 0) return false;
        Building building = worker.getCurrentHex().getBuilding();
        return building != null && building.stationWorker(worker, apCost);
    }

    public boolean leaveFacility(Worker worker) {
        return worker != null && worker.isWorking() && worker.getWorkplace().removeWorker(worker);
    }
}

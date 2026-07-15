package controller.unit;

import model.units.Worker;

public class WorkerController {

    public boolean stationWorker(Worker worker, int apCost) {
        if (worker != null && worker.canStation(apCost) && worker.getCurrentHex().getBuilding() != null) {
            worker.station(apCost);
            return true;
        }
        return false;
    }

    public boolean leaveFacility(Worker worker) {
        if (worker != null && worker.isWorking()) {
            worker.leave();
            return true;
        }
        return false;
    }
}
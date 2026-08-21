package controller.unit;

import model.buildings.Building;
import model.units.Worker;

public class WorkerController {

    public WorkerAvailability getStationAvailability(Worker worker, int apCost) {
        if (worker == null) return WorkerAvailability.unavailable("Select a Worker first.");
        if (apCost <= 0) return WorkerAvailability.unavailable("Action Point cost must be positive.");
        if (!worker.isAlive()) return WorkerAvailability.unavailable("This Worker is no longer active.");
        if (worker.isWorking()) return WorkerAvailability.unavailable("This Worker is already stationed.");
        if (worker.getCurrentHex() == null) return WorkerAvailability.unavailable("Worker is not placed on the map.");
        Building building = worker.getCurrentHex().getBuilding();
        if (building == null) return WorkerAvailability.unavailable("This hex has no productive building.");
        if (!building.isActive()) return WorkerAvailability.unavailable("This building is inactive.");
        if (!building.isOwnedBy(worker.getOwnerId())) {
            return WorkerAvailability.unavailable("Workers can only enter buildings owned by the same player.");
        }
        if (building.getWorkerCapacity() <= 0) {
            return WorkerAvailability.unavailable("This building has no Worker slots.");
        }
        if (building.getStationedWorkers().size() >= building.getWorkerCapacity()) {
            return WorkerAvailability.unavailable("All Worker slots in this building are occupied.");
        }
        if (worker.getActionPoints() < apCost) {
            return WorkerAvailability.unavailable("Worker needs " + apCost + " Action Point.");
        }
        return WorkerAvailability.available("Station this Worker to produce resources at Turn end.");
    }

    public WorkerAvailability getReleaseAvailability(Worker worker) {
        if (worker == null || !worker.isAlive()) return WorkerAvailability.unavailable("Worker is unavailable.");
        if (!worker.isWorking() || worker.getWorkplace() == null) {
            return WorkerAvailability.unavailable("This Worker is not stationed.");
        }
        return WorkerAvailability.available("Release this Worker from the current building.");
    }

    public boolean stationWorker(Worker worker, int apCost) {
        if (!getStationAvailability(worker, apCost).available()) return false;
        Building building = worker.getCurrentHex().getBuilding();
        return building.stationWorker(worker, apCost);
    }

    public boolean leaveFacility(Worker worker) {
        return getReleaseAvailability(worker).available() && worker.getWorkplace().removeWorker(worker);
    }
}

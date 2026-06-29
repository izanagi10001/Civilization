package model;

import java.util.ArrayList;
import java.util.List;

public abstract class Improvement {
    protected Hex toBuildHex;
    protected List<Worker> stationWorkers;
    protected boolean isFunctional;
    protected final int maxWorkers;
    protected int missedUpkeepTurns;

    public Improvement(Hex toBuildHex, int maxWorkers) {
        this.toBuildHex = toBuildHex;
        this.stationWorkers = new ArrayList<>();
        this.isFunctional = true;
        this.maxWorkers = maxWorkers;
        this.missedUpkeepTurns = 0;
    }

    public boolean canAssignWorker() {
        return isFunctional && stationWorker.size() < maxWorkers;
    }

    public void assignWorker(Worker worker) {
        if (canAssignWorker()) {
            stationWorker.add(worker);
        }
    }

    public void removeWorker(Worker worker) {
        if (stationWorker.contains(worker)) {
            stationWorker.remove(worker);
        }
    }

    public void handleUpkeep(boolean hasEnoughResource) {
        if (!hasEnoughResource) {
            missedUpkeepTurns += 1;
            if (missedUpkeepTurns >= 3) {
                isFunctional = false;
                stationWorker.clear();

            }
        } else {
            missedUpkeepTurns = 0;
        }
    }

    public boolean isFunctional() {
        return isFunctional;
    }


}

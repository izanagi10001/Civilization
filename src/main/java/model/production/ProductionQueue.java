package model.production;

import model.buildings.TownHall;
import model.map.GameMap;
import model.units.Unit;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

public class ProductionQueue {

    private Queue<ProductionTask> tasks;

    public ProductionQueue() {
        this.tasks = new LinkedList<>();
    }

    public void addTask(ProductionTask task) {
        if (task != null) {
            tasks.add(task);
        }
    }

    public void progressTurn(TownHall townHall, GameMap gameMap, List<Unit> activeUnits) {
        ProductionTask currentTask = tasks.peek();

        if (currentTask != null) {
            currentTask.progress();

            if (currentTask.isFinished()) {
                currentTask.onCompletion(townHall, gameMap, activeUnits);
                tasks.poll();
            }
        }
    }

    public ProductionTask getCurrentTask() {
        return tasks.peek();
    }

    public boolean isEmpty() {
        return tasks.isEmpty();
    }
}
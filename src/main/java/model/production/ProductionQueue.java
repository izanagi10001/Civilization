package model.production;

import model.buildings.TownHall;
import java.util.LinkedList;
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

    public void progressTurn(TownHall townHall) {
        ProductionTask currentTask = tasks.peek();

        if (currentTask != null) {
            currentTask.progress();

            if (currentTask.isFinished()) {
                currentTask.onCompletion(townHall);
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
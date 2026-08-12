package model.production;

import model.game.GameState;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedList;
import java.util.Queue;

public final class ProductionQueue implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Queue<ProductionTask> tasks = new LinkedList<>();

    public boolean addTask(ProductionTask task) {
        return task != null && tasks.isEmpty() && tasks.add(task);
    }

    public void progressTurn(GameState state) {
        ProductionTask currentTask = tasks.peek();
        if (currentTask == null) return;
        currentTask.progress();
        if (currentTask.isFinished() && currentTask.onCompletion(state)) {
            tasks.poll();
        }
    }

    public ProductionTask getCurrentTask() {
        return tasks.peek();
    }

    public boolean isEmpty() {
        return tasks.isEmpty();
    }
}

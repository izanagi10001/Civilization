package controller;

import model.buildings.TownHall;
import model.map.GameMap;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.units.Unit;
import java.util.List;

public class TurnController {

    private final GameController gameController;

    public TurnController(GameController gameController) {
        this.gameController = gameController;
    }

    public void endTurn() {
        gameController.purgeDeadUnits();

        List<Unit> units = gameController.getActiveUnits();
        TownHall townHall = gameController.getPlayerTownHall();
        Treasury treasury = townHall.getTreasury();
        GameMap gameMap = gameController.getGameMap();

        renewActionPoints(units);
        processProduction(townHall, gameMap, units);
        deductUpkeep(units, treasury);
        checkStarvation(units, treasury);

        gameController.purgeDeadUnits();
        gameController.incrementTurn();
    }

    private void renewActionPoints(List<Unit> units) {
        for (Unit unit : units) {
            unit.resetActionPoints();
        }
    }

    private void processProduction(TownHall townHall, GameMap gameMap, List<Unit> units) {
        townHall.produceResources();
        townHall.progressProduction(gameMap, units);
    }

    private void deductUpkeep(List<Unit> units, Treasury treasury) {
        int totalFoodNeeded = 0;

        for (Unit unit : units) {
            totalFoodNeeded += unit.getFoodUpkeep();
        }

        int currentFood = treasury.getInventory(ResourceType.FOOD).getAmount();

        if (currentFood >= totalFoodNeeded) {
            treasury.consumeResource(ResourceType.FOOD, totalFoodNeeded);
        } else {
            treasury.consumeResource(ResourceType.FOOD, currentFood);
        }
    }

    private void checkStarvation(List<Unit> units, Treasury treasury) {
        if (treasury.getInventory(ResourceType.FOOD).getAmount() <= 0) {
            for (Unit unit : units) {
                unit.applyStarvationPenalty();
            }
        }
    }
}
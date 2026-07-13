package controller;

import model.buildings.TownHall;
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
        List<Unit> units = gameController.getActiveUnits();
        TownHall townHall = gameController.getPlayerTownHall();
        Treasury treasury = townHall.getTreasury();

        renewActionPoints(units);
        processProduction(townHall);
        deductUpkeep(units, treasury);
        checkStarvation(units, treasury);
        gameController.incrementTurn();
    }

    private void renewActionPoints(List<Unit> units) {
        for (Unit unit : units) {
            if (unit.isAlive()) {
                unit.resetActionPoints();
            }
        }
    }

    private void processProduction(TownHall townHall) {
        townHall.produceResources();

        if (townHall.getUnitQueue() != null) {
            townHall.getUnitQueue().progressTurn(townHall);
        }
        if (townHall.getTechnologyQueue() != null) {
            townHall.getTechnologyQueue().progressTurn(townHall);
        }
    }

    private void deductUpkeep(List<Unit> units, Treasury treasury) {
        int totalFoodNeeded = 0;

        for (Unit unit : units) {
            if (unit.isAlive()) {
                totalFoodNeeded += unit.getFoodUpkeep();
            }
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
                if (unit.isAlive()) {
                    unit.applyStarvationPenalty();
                }
            }
        }
    }
}
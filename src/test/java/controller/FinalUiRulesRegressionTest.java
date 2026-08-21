package controller;

import controller.unit.BorderExpanderController;
import controller.unit.WorkerController;
import model.buildings.Farm;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.units.BorderExpander;
import model.units.Worker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinalUiRulesRegressionTest {
    @Test
    void borderExpansionClaimsOnlyHexesOutsideNeutralTribeControl() {
        OwnerId playerId = OwnerId.create();
        Hex[] row = row(5);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(row[0]));
        row[0].setInsideBorder(true);
        Tribe tribe = new Tribe("Protected Tribe", TribeType.FARMER, row[4]);
        BorderExpander expander = new BorderExpander(playerId, row[2]);
        GameState state = new GameState(map, playerId, new DeterministicRandom(40_040L),
                townHall, List.of(expander), List.of(tribe));
        BorderExpanderController controller = new BorderExpanderController(state);

        assertTrue(controller.getExpansionAvailability(expander, 1).available());
        assertTrue(controller.expandBorder(expander, 1));

        assertTrue(row[1].isInsideBorder());
        assertTrue(row[2].isInsideBorder());
        assertFalse(row[3].isInsideBorder());
        assertFalse(expander.isAlive());
        assertNull(expander.getCurrentHex());
    }

    @Test
    void workerAvailabilityExplainsBuildingAndCapacityRequirements() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = new Hex(0, 0, 100, TerrainType.GRASSLAND, ResourceType.FOOD);
        Worker worker = new Worker(ownerId, hex);
        WorkerController controller = new WorkerController();

        assertFalse(controller.getStationAvailability(worker, 1).available());
        assertTrue(controller.getStationAvailability(worker, 1).message().contains("no productive building"));

        Farm farm = new Farm(ownerId);
        assertTrue(farm.placeOn(hex));

        assertTrue(controller.getStationAvailability(worker, 1).available());
        assertTrue(controller.stationWorker(worker, 1));
        assertTrue(controller.getReleaseAvailability(worker).available());
        assertTrue(controller.leaveFacility(worker));
    }

    private Hex[] row(int width) {
        Hex[] row = new Hex[width];
        for (int column = 0; column < width; column++) {
            row[column] = new Hex(0, column, 0, TerrainType.PLAINS, null);
            row[column].setDiscovered(true);
        }
        return row;
    }
}

package controller.rules;

import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;

import java.io.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class RulesFixture {
    private RulesFixture() {
    }

    static GameState game() {
        OwnerId owner = OwnerId.create();
        Hex[][] grid = new Hex[1][7];
        for (int column = 0; column < grid[0].length; column++) {
            grid[0][column] = new Hex(0, column, 500, TerrainType.PLAINS, ResourceType.FOOD);
            grid[0][column].setDiscovered(true);
            grid[0][column].setInsideBorder(true);
        }
        TownHall town = new TownHall(owner, 100, 20);
        assertTrue(town.placeOn(grid[0][0]));
        return new GameState(new GameMap(grid), owner, new DeterministicRandom(928L), town, List.of());
    }

    static Hex hex(GameState state, int column) {
        return state.getGameMap().getHex(0, column);
    }

    @SuppressWarnings("unchecked")
    static <T> T roundTrip(T value) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(value);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (T) input.readObject();
        }
    }
}

package model.technology.effect;

import model.buildings.TownHall;
import model.game.GameState;
import model.map.Hex;
import model.map.Wall;

public enum DefensiveArchitectureEffect implements TechnologyCompletionEffect {
    INSTANCE;

    @Override
    public void apply(GameState state) {
        TownHall townHall = state.getPlayerTownHall();
        townHall.applyDefensiveArchitecture();
        Hex townHex = townHall.getCurrentHex();
        if (townHex == null) return;
        state.getGameMap().getEdges().stream()
                .filter(edge -> edge.contains(townHex))
                .filter(edge -> edge.getWall().isEmpty())
                .forEach(edge -> edge.placeWall(new Wall(townHall.getOwnerId()), townHex));
    }
}

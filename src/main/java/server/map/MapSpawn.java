package server.map;

public record MapSpawn(int index, int row, int column) {
    public MapSpawn {
        if (index < 0) throw new IllegalArgumentException("index cannot be negative");
        if (row < 0 || column < 0) throw new IllegalArgumentException("spawn coordinate cannot be negative");
    }
}

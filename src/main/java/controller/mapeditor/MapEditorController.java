package controller.mapeditor;

import model.editor.MapDesign;
import model.editor.MapDesignEdge;
import model.generator.MapGenerationSettings;
import model.map.TerrainType;
import model.resources.ResourceType;
import util.save.MapDesignStore;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

public final class MapEditorController {
    private final MapDesignStore store;
    private MapDesign design;

    public MapEditorController(MapDesignStore store) {
        this.store = Objects.requireNonNull(store, "store");
        design = new MapDesign(MapGenerationSettings.STANDARD.width(), MapGenerationSettings.STANDARD.height());
    }

    public void newDesign(int width, int height) {
        design = new MapDesign(width, height);
    }

    public void paintTerrain(int row, int column, TerrainType terrain) {
        design = design.withTerrain(row, column, terrain);
    }

    public void paintResource(int row, int column, ResourceType resource) {
        design = design.withResource(row, column, resource);
    }

    public void toggleRiver(int firstRow, int firstColumn, int secondRow, int secondColumn) {
        design = design.toggledRiver(MapDesignEdge.between(firstRow, firstColumn, secondRow, secondColumn));
    }

    public void toggleWall(int firstRow, int firstColumn, int secondRow, int secondColumn) {
        design = design.toggledWall(MapDesignEdge.between(firstRow, firstColumn, secondRow, secondColumn));
    }

    public void save(Path path) throws IOException {
        store.save(path, design);
    }

    public void load(Path path) throws IOException {
        design = store.load(path);
    }

    public MapDesign getDesign() {
        return design;
    }
}

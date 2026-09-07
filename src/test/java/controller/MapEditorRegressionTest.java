package controller;

import controller.mapeditor.MapEditorController;
import model.editor.MapDesign;
import model.editor.MapDesignEdge;
import model.editor.MapDesignGameMapFactory;
import model.entity.OwnerId;
import model.map.TerrainType;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.save.MapDesignFileStore;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class MapEditorRegressionTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void editorPaintsEveryRequiredLayerAndPersistsIt() throws Exception {
        MapEditorController editor = new MapEditorController(new MapDesignFileStore());
        editor.newDesign(16, 14);
        editor.paintTerrain(1, 1, TerrainType.FOREST);
        editor.paintResource(1, 1, ResourceType.WOOD);
        editor.paintTerrain(2, 2, TerrainType.VOLCANO);
        editor.toggleRiver(3, 3, 3, 4);
        editor.toggleWall(4, 4, 4, 5);
        Path savedMap = temporaryDirectory.resolve("complete.civmap");

        editor.save(savedMap);
        editor.newDesign(12, 12);
        editor.load(savedMap);

        MapDesign restored = editor.getDesign();
        assertEquals(16, restored.width());
        assertEquals(14, restored.height());
        assertEquals(TerrainType.FOREST, restored.getTerrain(1, 1));
        assertEquals(ResourceType.WOOD, restored.getResource(1, 1));
        assertEquals(TerrainType.VOLCANO, restored.getTerrain(2, 2));
        assertTrue(restored.rivers().contains(MapDesignEdge.between(3, 3, 3, 4)));
        assertTrue(restored.walls().contains(MapDesignEdge.between(4, 4, 4, 5)));
    }

    @Test
    void editorEnforcesResourceAndStartingAreaRules() {
        MapDesign design = new MapDesign(12, 12)
                .withTerrain(1, 1, TerrainType.SEA);

        assertThrows(IllegalArgumentException.class,
                () -> design.withResource(1, 1, ResourceType.IRON));
        assertTrue(design.canStartGame());

        MapDesign blockedCenter = design.withTerrain(6, 6, TerrainType.SEA);
        assertFalse(blockedCenter.canStartGame());
    }

    @Test
    void savedDesignCreatesPlayableTerrainResourcesRiversAndWalls() {
        OwnerId player = OwnerId.create();
        MapDesign design = new MapDesign(12, 12)
                .withTerrain(1, 1, TerrainType.MOUNTAIN)
                .withResource(1, 1, ResourceType.IRON)
                .toggledRiver(MapDesignEdge.between(2, 2, 2, 3))
                .toggledWall(MapDesignEdge.between(3, 3, 3, 4));

        var map = new MapDesignGameMapFactory().create(design, player);

        assertEquals(TerrainType.MOUNTAIN, map.getHex(1, 1).getTerrainType());
        assertEquals(ResourceType.IRON, map.getHex(1, 1).getResourceType());
        assertEquals(MapDesign.DEFAULT_RESOURCE_CAPACITY, map.getHex(1, 1).getResourceCapacity());
        assertTrue(map.getEdge(map.getHex(2, 2), map.getHex(2, 3)).orElseThrow().hasRiver());
        assertTrue(map.getEdge(map.getHex(3, 3), map.getHex(3, 4)).orElseThrow().getWall().isPresent());
    }

    @Test
    void editedMapStartsThroughTheRealGameInitializer() {
        MapDesign design = new MapDesign(14, 12)
                .withTerrain(1, 1, TerrainType.FOREST)
                .withResource(1, 1, ResourceType.WOOD);

        var state = new GameInitializer(() -> 8401L).setupNewGame(design);

        assertEquals(14, state.getGameMap().getWidth());
        assertEquals(12, state.getGameMap().getHeight());
        assertEquals(TerrainType.FOREST, state.getGameMap().getHex(1, 1).getTerrainType());
        assertEquals(ResourceType.WOOD, state.getGameMap().getHex(1, 1).getResourceType());
        assertNotNull(state.getPlayerTownHall().getCurrentHex());
        assertEquals(5, state.getPlayerUnits().size());
    }
}

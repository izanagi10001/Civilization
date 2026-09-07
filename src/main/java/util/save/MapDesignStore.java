package util.save;

import model.editor.MapDesign;

import java.io.IOException;
import java.nio.file.Path;

public interface MapDesignStore {
    void save(Path path, MapDesign design) throws IOException;

    MapDesign load(Path path) throws IOException;
}

package util.save;

import model.editor.MapDesign;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

public final class MapDesignFileStore implements MapDesignStore {
    @Override
    public void save(Path path, MapDesign design) throws IOException {
        Path target = Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
        Objects.requireNonNull(design, "design");
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try (var output = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) {
            output.writeObject(design);
        }
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException unsupportedAtomicMove) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Override
    public MapDesign load(Path path) throws IOException {
        Path source = Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
        try (var input = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(source)))) {
            Object value = input.readObject();
            if (value instanceof MapDesign design) return design;
            throw new IOException("The selected file is not a Civilization map design");
        } catch (ClassNotFoundException exception) {
            throw new IOException("This map design uses an unsupported format", exception);
        }
    }
}

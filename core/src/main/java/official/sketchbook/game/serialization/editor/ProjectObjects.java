package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.serialization.SaveSlots;
import official.sketchbook.game.util.path.SerializationPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.util.List;

import static official.sketchbook.game.util.path.SerializationPaths.*;

/** Arquivos do projeto. Exclusões preservam a pasta e o nome de origem na lixeira. */
public final class ProjectObjects {
    private final Path root = Gdx.files.external(ROOT).file().toPath().toAbsolutePath().normalize();
    private final Path trash = root.resolve("editor/trash");

    public record Deleted(Path stored, Path original) {}

    private boolean allowed(Path path) {
        return path.startsWith(root.resolve(Blueprints.BP_ROOT)) || path.startsWith(root.resolve(getCurrentSaveFilePath()));
    }

    private void check(Path path) throws IOException {
        if (!allowed(path) || !path.getFileName().toString().endsWith(".json")) {
            throw new IOException("Select the active save or a blueprint");
        }
        for (Path p = path; !p.equals(root); p = p.getParent()) {
            if (Files.isSymbolicLink(p)) throw new IOException("Linked files are not supported");
        }
    }

    public Deleted delete(FileHandle file, Class<?> model) throws IOException {
        var path = file.file().toPath().toAbsolutePath().normalize();
        check(path);
        var spec = model.getAnnotation(Editable.class);
        if (spec == null || spec.kind() == Editable.Kind.EMBEDDED
            || (spec.kind() == Editable.Kind.BLUEPRINT) != path.startsWith(root.resolve(Blueprints.BP_ROOT))) {
            throw new IOException("Not an editable project file");
        }
        if (!Files.isRegularFile(path)) throw new IOException("File unavailable");
        Files.createDirectories(trash);
        Path target = Files.createTempDirectory(trash, "item-").resolve(root.relativize(path) + ".deleted");
        Files.createDirectories(target.getParent());
        if (spec.kind() == Editable.Kind.STATE) SaveSlots.markAssembled();
        Files.move(path, target);
        return new Deleted(target, path);
    }

    public List<Deleted> deleted() throws IOException {
        if (!Files.isDirectory(trash)) return List.of();
        try (var paths = Files.walk(trash)) {
            return paths.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".json.deleted"))
                .map(p -> {
                    var relative = trash.relativize(p);
                    var name = relative.subpath(1, relative.getNameCount()).toString();
                    return new Deleted(p, root.resolve(name.substring(0, name.length() - ".deleted".length())));
                }).filter(item -> allowed(item.original())).toList();
        }
    }

    public String relative(Path file) {
        return root.relativize(file.toAbsolutePath().normalize()).toString();
    }

    public void restore(Deleted item) throws IOException {
        if (!deleted().contains(item)) throw new IOException("File unavailable");
        check(item.original());
        ensureFree(item.original());
        Files.createDirectories(item.original().getParent());
        Files.move(item.stored(), item.original());
    }

    private void ensureFree(Path path) throws IOException {
        if (Files.exists(path)) throw new IOException("Already exists: " + relative(path));
    }

    public FileHandle create(String directory, String name, Object model) throws IOException {
        if (name == null || !name.matches("[\\p{L}\\p{N}_-][\\p{L}\\p{N}_ .-]{0,95}")) {
            throw new IOException("Use a name without path separators");
        }
        Path path = root.resolve(directory).resolve(name + ".json").normalize();
        check(path);
        var spec = model.getClass().getAnnotation(Editable.class);
        if (spec == null || spec.kind() == Editable.Kind.EMBEDDED) throw new IOException("Unsupported model");
        boolean state = spec.kind() == Editable.Kind.STATE;
        if (state != path.startsWith(root.resolve(getCurrentSaveFilePath()))) {
            throw new IOException("Wrong destination for object type");
        }
        if (state && !SaveSlots.available().contains(SerializationPaths.World.CURRENT_SAVE_INDEX)) {
            throw new IOException("Create a save first");
        }
        var text = SaveDataJson.toJson(SaveMapper.document(model));
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), ".object-", ".tmp");
        try {
            Files.writeString(temp, text);
            SaveMapper.document(SaveDataJson.fromJson(text), model.getClass());
            if (state) SaveSlots.markAssembled();
            // A BP é a origem dos dados. Cada state tem seu próprio arquivo no slot.
            for (int copy = 2; ; copy++) {
                try {
                    Files.move(temp, path);
                    break;
                } catch (FileAlreadyExistsException collision) {
                    if (!state) throw new IOException("Already exists: " + relative(path), collision);
                    path = path.resolveSibling(name + "_" + copy + ".json");
                }
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        return Gdx.files.external(ROOT + relative(path));
    }
}

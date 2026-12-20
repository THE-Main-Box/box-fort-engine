package official.sketchbook.game.serialization;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.engine.util.serialization.persistance.SaveManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.game.util.path.SerializationPaths.SAVE_ROOT;
import static official.sketchbook.game.world_gen.serialization.world.WorldSave.WORLD_FILE;

public final class SaveSlots {
    private SaveSlots() {}

    private static FileHandle root() {
        return Gdx.files.external(SerializationPaths.ROOT + SAVE_ROOT);
    }

    public static List<Integer> available() {
        var slots = new ArrayList<Integer>();
        for (var entry : root().list()) {
            if (!entry.isDirectory() || Files.isSymbolicLink(entry.file().toPath())) continue;
            try {
                int slot = Integer.parseInt(entry.name());
                if (slot >= 0 && entry.name().equals(Integer.toString(slot))) slots.add(slot);
            } catch (NumberFormatException ignored) {
                // Diretórios temporários e outros arquivos não são slots.
            }
        }
        slots.sort(Integer::compare);
        return slots;
    }

    public static void select(int slot) {
        if (!available().contains(slot)) throw new IllegalArgumentException("Save unavailable: " + slot);
        selectedWorld = null;
        SerializationPaths.World.CURRENT_SAVE_INDEX = slot;
    }

    /** Publica o slot apenas depois de gravar os três estados, sem substituir diretórios existentes. */
    public static int create() throws IOException {
        return create(false);
    }

    public static int createEmpty() throws IOException {
        return create(true);
    }

    private static Path marker() {
        return Gdx.files.external(SerializationPaths.ROOT + SerializationPaths.getCurrentSaveFilePath())
            .file().toPath().resolve(".assembled");
    }

    public static boolean assembled() {
        return Files.isRegularFile(marker());
    }

    // O jogo usa um mundo e um jogador principal. Se o original sair, usa a primeira cópia.
    private static FileHandle primary(String directory, String name) {
        var folder = Gdx.files.external(SerializationPaths.ROOT + directory);
        var original = folder.child(name);
        if (!assembled() || original.exists()) return original;
        String prefix = original.nameWithoutExtension() + "_";
        return java.util.Arrays.stream(folder.list(".json"))
            .filter(file -> !file.isDirectory() && file.name().startsWith(prefix))
            .filter(file -> file.nameWithoutExtension().substring(prefix.length()).matches("[0-9]+"))
            .min(java.util.Comparator.comparingInt((FileHandle file) -> file.name().length())
                .thenComparing(FileHandle::name))
            .orElse(original);
    }

    private static FileHandle selectedWorld;

    public static void selectWorld(FileHandle file) {
        var folder = Gdx.files.external(SerializationPaths.ROOT + SerializationPaths.getCurrentSaveFilePath());
        if (!file.parent().file().equals(folder.file())) throw new IllegalArgumentException("Wrong slot");
        selectedWorld = file;
    }

    public static FileHandle worldFile() {
        if (selectedWorld != null && selectedWorld.exists()
            && selectedWorld.parent().file().equals(marker().getParent().toFile())) return selectedWorld;
        return primaryWorld();
    }

    public static FileHandle primaryWorld() {
        return primary(SerializationPaths.getCurrentSaveFilePath(), WORLD_FILE);
    }

    public static String missingRequiredState() {
        if (!worldFile().exists()) return assembled() ? "World" : null;
        try {
            if (SaveFileLoader.readWorld(new SaveManager()).rooms.isEmpty()) return "Room";
        } catch (RuntimeException error) {
            Gdx.app.error("World", "Invalid save", error);
            return "valid World";
        }
        return null;
    }

    public static void markAssembled() throws IOException {
        if (!assembled()) Files.createFile(marker());
    }

    private static int create(boolean empty) throws IOException {
        var directory = root().file().toPath();
        Files.createDirectories(directory);
        int slot = 0;
        while (Files.exists(directory.resolve(Integer.toString(slot)))) slot++;
        var staging = Files.createTempDirectory(directory, ".new-");
        try {
            if (!empty) SaveFileLoader.writeInitialStates(SAVE_ROOT + staging.getFileName());
            Files.createFile(staging.resolve(".assembled"));
            Files.move(staging, directory.resolve(Integer.toString(slot)));
        } finally {
            if (Files.exists(staging)) new FileHandle(staging.toFile()).deleteDirectory();
        }
        return slot;
    }
}

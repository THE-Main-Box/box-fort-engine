package official.sketchbook.game.serialization;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.game.util.path.SerializationPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.game.util.path.SerializationPaths.SAVE_ROOT;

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
        SerializationPaths.World.CURRENT_SAVE_INDEX = slot;
    }

    /** Publica o slot apenas depois de gravar os três estados, sem substituir diretórios existentes. */
    public static int create() throws IOException {
        var directory = root().file().toPath();
        Files.createDirectories(directory);
        int slot = 0;
        while (Files.exists(directory.resolve(Integer.toString(slot)))) slot++;
        var staging = Files.createTempDirectory(directory, ".new-");
        try {
            SaveFileLoader.writeInitialStates(SAVE_ROOT + staging.getFileName());
            Files.move(staging, directory.resolve(Integer.toString(slot)));
        } finally {
            if (Files.exists(staging)) new FileHandle(staging.toFile()).deleteDirectory();
        }
        return slot;
    }
}

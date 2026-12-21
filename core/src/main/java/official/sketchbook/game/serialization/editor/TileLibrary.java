package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.game.util.path.SerializationPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.util.*;

public final class TileLibrary {
    private TileLibrary() {}

    public record Sheet(String asset, int width, int height) {
        public Sheet {
            if (width < 1 || height < 1) throw new IllegalArgumentException("Use positive tile sizes");
        }
        public JsonValue sprite(int col, int row) {
            var value = new JsonValue(JsonValue.ValueType.object);
            value.addChild("asset",new JsonValue(asset));
            value.addChild("width",new JsonValue(width));
            value.addChild("height",new JsonValue(height));
            value.addChild("offset_x",new JsonValue(0));
            value.addChild("offset_y",new JsonValue(0));
            value.addChild("rotation",new JsonValue(0));
            if (col >= 0) {
                value.addChild("src_x",new JsonValue(col*width));
                value.addChild("src_y",new JsonValue(row*height));
                value.addChild("src_width",new JsonValue(width));
                value.addChild("src_height",new JsonValue(height));
            }
            return value;
        }
    }

    private static FileHandle library() { return Gdx.files.external(SerializationPaths.ROOT+"images/"); }

    public static Set<String> images() {
        var assets = new TreeSet<String>();
        for (var key : Gdx.files.internal("assets.txt").readString().lines().toList())
            if (BlueprintImages.supported(Gdx.files.internal(key))) assets.add(key);
        collect(library(), "library/", assets);
        return assets;
    }

    private static void collect(FileHandle dir, String prefix, Set<String> assets) {
        for (var file : dir.list()) {
            if (Files.isSymbolicLink(file.file().toPath())) continue;
            if (file.isDirectory()) collect(file, prefix+file.name()+"/", assets);
            else if (BlueprintImages.supported(file)) assets.add(prefix+file.name());
        }
    }

    private static String safeName(String name) {
        if (!name.matches("[a-zA-Z0-9_-]{1,64}")) throw new IllegalArgumentException("Use letters, numbers, - or _");
        return name;
    }

    public static List<FileHandle> sets() {
        var files = library().child("tilesets").list(".json");
        Arrays.sort(files, Comparator.comparing(FileHandle::name));
        return Arrays.asList(files);
    }

    public static Sheet read(FileHandle file) {
        var json = new JsonReader().parse(file);
        return new Sheet(json.getString("asset"), json.getInt("width"), json.getInt("height"));
    }

    public static void save(String name, Sheet sheet) throws IOException {
        var file = library().child("tilesets/"+safeName(name)+".json");
        if (file.exists()) throw new IllegalArgumentException("Tileset already exists");
        var data = new JsonValue(JsonValue.ValueType.object);
        data.addChild("asset", new JsonValue(sheet.asset));
        data.addChild("width", new JsonValue(sheet.width));
        data.addChild("height", new JsonValue(sheet.height));
        EditorDocument.write(file, data.prettyPrint(JsonWriter.OutputType.json, 120));
    }

    /** Empacota uma imagem por célula, na ordem escolhida. */
    public static Sheet pack(String name, List<String> assets, int w, int h, int columns) {
        if (assets.isEmpty()) throw new IllegalArgumentException("Select images");
        columns = Math.min(columns,assets.size());
        if (columns < 1 || w < 1 || h < 1 || (long)w*columns > 4096
            || (long)h*((assets.size()+columns-1)/columns) > 4096)
            throw new IllegalArgumentException("Sheet size must be between 1 and 4096 px per axis");
        var file = library().child(safeName(name)+".png");
        if (file.exists()) throw new IllegalArgumentException("Image already exists");
        var pixels = new Pixmap(w*columns,h*((assets.size()+columns-1)/columns),Pixmap.Format.RGBA8888);
        try {
            pixels.setBlending(Pixmap.Blending.None);
            pixels.setFilter(Pixmap.Filter.NearestNeighbour);
            for (int i=0; i<assets.size(); i++) {
                var input = new Pixmap(BlueprintImages.resolve(assets.get(i)));
                try {
                    pixels.drawPixmap(input,0,0,input.getWidth(),input.getHeight(),(i%columns)*w,(i/columns)*h,w,h);
                } finally { input.dispose(); }
            }
            library().mkdirs();
            PixmapIO.writePNG(file,pixels);
            return new Sheet("library/"+file.name(), w,h);
        } finally { pixels.dispose(); }
    }
}

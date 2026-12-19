package official.sketchbook.engine.world_gen.blueprint;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import java.util.HashMap;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Biblioteca compartilhada entre o editor e as sessões de teste, no thread gráfico. */
public final class BlueprintImages {
    private static final HashMap<String, Texture> cache = new HashMap<>();
    private static final Set<String> formats = Set.of("png","jpg","jpeg","bmp","tga");
    private static FileHandle library;

    private BlueprintImages() {}

    public static void init(FileHandle folder) { library=folder; }
    public static FileHandle[] files() { return library.list(); }
    public static boolean supported(FileHandle file) {
        return formats.contains(file.extension().toLowerCase(Locale.ROOT));
    }

    public static String importFile(FileHandle file) {
        if (!supported(file)) throw new IllegalArgumentException("Use PNG, JPG, BMP ou TGA");
        byte[] bytes=file.readBytes();
        String name=file.nameWithoutExtension().replaceAll("[^A-Za-z0-9_-]","_");
        String key=name+"-"+UUID.nameUUIDFromBytes(bytes)+"."+file.extension().toLowerCase(Locale.ROOT);
        var target=library.child(key);
        if (!target.exists()) {
            Texture texture=load(file);
            try {
                target.writeBytes(bytes,false);
                cache.put("library/"+key,texture);
            } catch (RuntimeException error) {
                texture.dispose();
                throw error;
            }
        }
        return "library/"+key;
    }

    private static Texture load(FileHandle file) {
        Texture texture=new Texture(file,false);
        texture.setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest);
        return texture;
    }

    public static Texture get(String key) {
        if (cache.containsKey(key)) return cache.get(key);
        Texture texture=null;
        try {
            if (key.contains("..") || key.contains("\\") || key.startsWith("/"))
                throw new IllegalArgumentException("Caminho inválido");
            var file=key.startsWith("library/") ? library.child(key.substring(8)) : Gdx.files.internal(key);
            if (!supported(file)) throw new IllegalArgumentException("Formato não suportado");
            texture=load(file);
        } catch (RuntimeException error) {
            Gdx.app.error("Blueprint","Imagem indisponível: "+key,error);
        }
        cache.put(key,texture);
        return texture;
    }

    public static void dispose() {
        for (var texture:cache.values()) if (texture!=null) texture.dispose();
        cache.clear();
    }
}

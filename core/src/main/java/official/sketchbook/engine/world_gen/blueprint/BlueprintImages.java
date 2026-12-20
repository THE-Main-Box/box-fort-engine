package official.sketchbook.engine.world_gen.blueprint;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import java.util.HashMap;
import java.util.Locale;
import java.util.Set;

public final class BlueprintImages {
    private static final HashMap<String, Texture> cache = new HashMap<>();
    private static final Set<String> formats = Set.of("png","jpg","jpeg","bmp","tga");
    private static FileHandle library;

    private BlueprintImages() {}

    public static void init(FileHandle folder) { library=folder; }
    private static boolean supported(FileHandle file) {
        return formats.contains(file.extension().toLowerCase(Locale.ROOT));
    }


    private static Texture load(FileHandle file) {
        Texture texture=new Texture(file,false);
        texture.setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest);
        return texture;
    }

    public static FileHandle resolve(String key) {
        if (key.contains("..") || key.contains("\\") || key.startsWith("/"))
            throw new IllegalArgumentException("Caminho inválido");
        var file = key.startsWith("library/") ? library.child(key.substring(8)) : Gdx.files.internal(key);
        if (!supported(file)) throw new IllegalArgumentException("Formato não suportado");
        return file;
    }

    public static Texture get(String key) {
        if (cache.containsKey(key)) return cache.get(key);
        Texture texture=null;
        try {
            texture=load(resolve(key));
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

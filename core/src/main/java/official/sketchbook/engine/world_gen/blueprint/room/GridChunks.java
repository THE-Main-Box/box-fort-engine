package official.sketchbook.engine.world_gen.blueprint.room;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.util.TileClusterUtil;
import official.sketchbook.engine.world_gen.util.TileClusterUtil.ClusterRect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Grid [camada][y][x]. Zero é vazio. Cada retângulo usa [posição, id, largura, altura].
 * Uma célula isolada usa [~posição, id]. Posição = y * larguraDaGrid + x.
 * Uma camada muito fragmentada pode usar os próprios IDs em ordem de linha.
 */
public final class GridChunks implements EmbeddedSaveData {
    @SaveField private int width;
    @SaveField private int height;
    @SaveField private List<SaveData> layers = new ArrayList<>();

    public int width() { return width; }
    public int height() { return height; }
    public int layerCount() { return layers.size(); }

    public static GridChunks compress(int[][][] grid) {
        return compress(grid, z -> clusters(grid[z]));
    }

    /** Permite reutilizar o índice das camadas que não sofreram edição. */
    public static GridChunks compress(int[][][] grid, IntFunction<List<ClusterRect>> index) {
        if (grid == null || grid.length == 0 || grid[0] == null || grid[0].length == 0 || grid[0][0] == null) {
            throw invalid("grid vazia");
        }
        GridChunks result = new GridChunks();
        result.width = grid[0][0].length;
        result.height = grid[0].length;
        result.checkDimensions(grid.length);
        for (int z = 0; z < grid.length; z++) {
            int[][] layer = grid[z];
            if (layer == null || layer.length != result.height) throw invalid("alturas diferentes");
            for (int[] row : layer) {
                if (row == null || row.length != result.width) throw invalid("linha irregular");
            }
            result.layers.add(result.encode(layer, index.apply(z)));
        }
        return result;
    }

    private void checkDimensions(int count) {
        // Limita a expansão de um documento pequeno antes de alocar as linhas da grid.
        if (width <= 0 || height <= 0 || count <= 0 || (long) width * height > 16_777_216 / count) {
            throw invalid("dimensões inválidas ou mais de 16.777.216 células");
        }
    }

    public static List<ClusterRect> clusters(int[][] layer) {
        var result = TileClusterUtil.findClusters(layer, (a, b) -> a == b, true, 0);
        var rectangles = new ArrayList<ClusterRect>(result.size);
        for (var rect : result) rectangles.add(rect);
        return List.copyOf(rectangles);
    }

    private SaveData encode(int[][] layer, List<ClusterRect> rectangles) {
        List<Integer> values = new ArrayList<>();
        for (ClusterRect rect : rectangles) {
            int position = rect.y * width + rect.x;
            boolean single = rect.width == 1 && rect.height == 1;
            values.add(single ? ~position : position);
            values.add(layer[rect.y][rect.x]);
            if (!single) {
                values.add(rect.width);
                values.add(rect.height);
            }
            if (values.size() > width * height) {
                values.clear();
                for (int[] row : layer) for (int id : row) values.add(id);
                return new SaveData().putIntList("raw", values);
            }
        }
        return new SaveData().putIntList("chunks", values);
    }

    public record Decoded(int[][][] grid, List<List<ClusterRect>> clusters) {}

    public int[][][] decompress() {
        return decode().grid();
    }

    public Decoded decode() {
        checkDimensions(layers.size());
        int[][][] grid = new int[layers.size()][][];
        List<List<ClusterRect>> index = new ArrayList<>();
        for (int z = 0; z < layers.size(); z++) {
            SaveData layer = layers.get(z);
            if (layer.has("raw") == layer.has("chunks")) throw invalid("formato ambíguo na camada " + z);
            boolean raw = layer.has("raw");
            Object payload = layer.raw().get(raw ? "raw" : "chunks");
            if (!(payload instanceof List<?> values)) throw invalid("lista ausente na camada " + z);
            int[][] rows = new int[height][width];
            grid[z] = rows;
            if (raw) {
                if (values.size() != width * height) throw invalid("camada densa incompleta " + z);
                for (int i = 0; i < values.size(); i++) rows[i / width][i % width] = number(values, i);
                index.add(clusters(rows));
            } else {
                index.add(expand(values, rows, z));
            }
        }
        return new Decoded(grid, index);
    }

    private List<ClusterRect> expand(List<?> values, int[][] rows, int layer) {
        List<ClusterRect> result = new ArrayList<>();
        int i = 0;
        while (i < values.size()) {
            int code = number(values, i++);
            int position = code < 0 ? ~code : code;
            int id = number(values, i++);
            int w = code < 0 ? 1 : number(values, i++);
            int h = code < 0 ? 1 : number(values, i++);
            int x = position % width;
            int y = position / width;
            if (id == 0 || w <= 0 || h <= 0 || w > width - x || h > height - y) {
                throw invalid("retângulo inválido em " + layer + "/" + position);
            }
            for (int row = y; row < y + h; row++) {
                for (int col = x; col < x + w; col++) {
                    if (rows[row][col] != 0) throw invalid("sobreposição na camada " + layer);
                }
                Arrays.fill(rows[row], x, x + w, id);
            }
            result.add(new ClusterRect(x, y, w, h));
        }
        return List.copyOf(result);
    }

    private static int number(List<?> values, int index) {
        if (index >= values.size() || !(values.get(index) instanceof Number n) || n.doubleValue() != n.intValue()) {
            throw invalid("inteiro inválido ou ausente no índice " + index);
        }
        return n.intValue();
    }

    private static LocalToPersistenceDataCoherenceException invalid(String reason) {
        return new LocalToPersistenceDataCoherenceException("Grid: " + reason);
    }
}

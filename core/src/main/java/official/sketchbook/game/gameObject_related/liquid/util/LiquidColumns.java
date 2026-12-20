package official.sketchbook.game.gameObject_related.liquid.util;

import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Perfis verticais calculados uma vez, sem modificar a grade ou a geometria dos sólidos. */
public final class LiquidColumns {
    private record Column(int x, int base, int top, boolean exposed) {}
    private static final int RADIUS = 4;

    private LiquidColumns() {}

    public static List<LiquidRegion> build(PhysicalPlayableRoom room, int layer, int tile, int pixels,
                                            Map<Integer, Set<Integer>> solids) {
        var columns = new ArrayList<Column>();
        for (int x = 0; x < room.gridWidth; x++) {
            int base = -1;
            for (int y = 0; y <= room.gridHeight; y++) {
                boolean outside = y == room.gridHeight;
                int cell = outside ? 0 : room.getGridDataAt(layer, y, x);
                if (cell != tile && base == -1) continue;
                boolean blocked = !outside && solid(room, solids, x, y);
                if (cell == tile && !blocked) {
                    if (base < 0) base = y;
                } else if (base >= 0) {
                    columns.add(new Column(x, base, y, !blocked && cell == 0));
                    base = -1;
                }
            }
        }
        columns.sort(Comparator.comparingInt(Column::top).thenComparingInt(Column::x));
        var regions = new ArrayList<LiquidRegion>();
        for (int start = 0; start < columns.size();) {
            Column first = columns.get(start);
            int end = start + 1;
            while (end < columns.size()) {
                Column next = columns.get(end);
                if (next.x != first.x + end - start || next.top != first.top || next.exposed != first.exposed) break;
                end++;
            }
            float[] shadow = smooth(columns, start, end, pixels, room.getRoomYPos());
            boolean roofLeft = start > 0 && covered(columns.get(start - 1), first.x - 1, first.top);
            boolean roofRight = end < columns.size() && covered(columns.get(end), first.x + end - start, first.top);
            for (int i = start; i < end;) {
                Column c = columns.get(i);
                int j = i + 1;
                while (j < end && columns.get(j).base == c.base) j++;
                var region = new LiquidRegion(room.getRoomXPos() + c.x * pixels, room.getRoomYPos() + c.base * pixels,
                    (j - i) * pixels, (c.top - c.base) * pixels);
                region.setProfile(c.exposed, shadow, i - start, j - i, roofLeft, roofRight);
                regions.add(region);
                i = j;
            }
            start = end;
        }
        return regions;
    }

    private static boolean covered(Column column, int x, int level) {
        return column.x == x && column.top == level && !column.exposed;
    }

    private static boolean solid(PhysicalPlayableRoom room, Map<Integer, Set<Integer>> solids, int x, int y) {
        for (int z = 0; z < room.getLayerCount(); z++) {
            var ids = solids.get(room.getLayerGenerationStyle(z));
            if (ids != null && ids.contains(room.getGridDataAt(z, y, x))) return true;
        }
        return false;
    }

    // Kernel triangular nos vértices compartilhados. A sombra nunca atravessa o piso mais alto da junção.
    private static float[] smooth(List<Column> columns, int start, int end, int pixels, float origin) {
        // Alarga a sombra de saliências estreitas antes de filtrar, preservando as quinas do terreno.
        var ridge = new int[end - start];
        for (int i = start; i < end; i++) {
            for (int j = Math.max(start, i - 2); j <= Math.min(end - 1, i + 2); j++) {
                ridge[i - start] = Math.max(ridge[i - start], columns.get(j).base);
            }
        }
        var edge = new float[end - start + 1];
        for (int i = start; i <= end; i++) {
            float sum = 0, weights = 0;
            for (int j = Math.max(start, i - RADIUS); j < Math.min(end, i + RADIUS); j++) {
                float weight = RADIUS - Math.abs(j + .5f - i);
                sum += ridge[j - start] * weight;
                weights += weight;
            }
            int floor = Math.max(columns.get(Math.max(start, i - 1)).base, columns.get(Math.min(end - 1, i)).base);
            edge[i - start] = origin + pixels * Math.max(floor, sum / weights);
        }
        return edge;
    }
}

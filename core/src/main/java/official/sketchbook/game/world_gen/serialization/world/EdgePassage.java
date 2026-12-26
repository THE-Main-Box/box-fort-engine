package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.world_gen.blueprint.room.RoomExit;
import official.sketchbook.engine.world_gen.blueprint.room.SpawnPoint;
import java.util.HashSet;

/** Starter layout only. Once saved, the ordinary room records are authoritative. */
public record EdgePassage(int border, int widthTiles, int arrival) {
    public void connect(RoomState left, RoomState right) {
        if (left == right || border < 0 || widthTiles <= 0 || arrival <= border + widthTiles)
            throw new IllegalArgumentException("Invalid edge passage");
        if (!left.exits.isEmpty() || !right.exits.isEmpty()
            || !left.spawns.isEmpty() || !right.spawns.isEmpty()) return;
        if (!edge(left, right, true) || !edge(right, left, false)) {
            left.exits.clear();
            left.spawns.clear();
            right.exits.clear();
            right.spawns.clear();
        }
    }

    private boolean edge(RoomState room, RoomState target, boolean right) {
        int width = room.grid.width(), height = room.grid.height(), tile = room.tileSize;
        if (width <= arrival || tile <= 0) return false;
        int x = right ? width - border - widthTiles : border;
        var grid = room.grid.decompress();
        boolean[] blocked = new boolean[height + 1];
        blocked[height] = true;
        for (var data : room.generators) {
            if (!(GenerationStyle.read(data) instanceof GenerationStyle.Structure structure)) continue;
            var solids = new HashSet<Integer>();
            for (var t : structure.tiles) if (!t.sensor) solids.add(t.id);
            for (int z = 0; z < room.styles.length; z++) {
                if (room.styles[z] != structure.style) continue;
                for (int y = 0; y < height; y++) for (int i = x; i < x + widthTiles; i++)
                    blocked[y] |= solids.contains(grid[z][y][i]);
            }
        }
        int start = 0, longest = 0;
        var spawn = new SpawnPoint();
        spawn.id = right ? "east" : "west";
        spawn.x = (right ? width - arrival : arrival) * tile;
        for (int row = 0; row <= height; row++) {
            if (!blocked[row]) continue;
            if (row > start) {
                var exit = new RoomExit();
                exit.id = target.name + "-" + start;
                exit.x = x * tile;
                exit.y = start * tile;
                exit.width = widthTiles * tile;
                exit.height = (row - start) * tile;
                exit.targetRoom = target.id;
                exit.targetSpawn = right ? "west" : "east";
                exit.matchHeight = true;
                room.exits.add(exit);
                if (row - start > longest) {
                    longest = row - start;
                    spawn.y = (start + longest * .5f) * tile;
                }
            }
            start = row + 1;
        }
        room.spawns.add(spawn);
        return longest > 0;
    }
}

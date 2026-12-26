package official.sketchbook.game;

import official.sketchbook.game.serialization.editor.tiles.StyleEdits;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.serialization.editor.tiles.TileEditor;
import official.sketchbook.game.serialization.editor.tiles.TileEditor.Tool;
import official.sketchbook.engine.world_gen.blueprint.room.GridChunks;
import official.sketchbook.game.world_gen.serialization.world.*;
import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.serialization.editor.EditorDocument;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;

import java.nio.file.Files;

import static official.sketchbook.game.util.values.SurvivalKeys.*;

public final class SurvivalMetricsCheck {
    public static void main(String[] args) throws Exception {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        com.badlogic.gdx.physics.box2d.Box2D.init();
        DamageCheck.run();
        StepUpCheck.run();
        roomTransfers();
        tileTools();
        var legacy = SaveMapper.document(new PlayerBlueprint());
        legacy.raw().remove("sprite_drop_px");
        legacy.raw().remove("step_up");
        legacy.raw().remove("survival_metrics");
        var bp = SaveMapper.document(legacy, PlayerBlueprint.class);
        var metrics = new SurvivalMetricsComponent();
        metrics.configure(bp.survivalMetrics);
        var energy = metrics.get(ENERGY);
        assert metrics.has(OXYGEN) && metrics.has(LIFE);
        assert !metrics.tryConsume("missing", 1);
        assert !metrics.tryConsume(ENERGY, -3);
        assert !metrics.tryConsume(ENERGY, Float.NaN);
        assert !metrics.tryConsume(ENERGY, 101);
        assert energy.value() == 100;
        assert metrics.tryConsume(ENERGY, 20);
        energy.setRate(-5);
        metrics.update(0.5f);
        assert energy.value() == 77.5f;
        energy.setEnabled(false);
        metrics.update(2);
        assert !metrics.tryConsume(ENERGY, 1) && energy.value() == 77.5f;
        var state = new PlayerState();
        state.player = new PlayerBlueprint();
        state.player.survivalMetrics = metrics.snapshot();
        energy.setEnabled(true);
        energy.add(-500);
        assert energy.value() == 0;
        energy.setRate(10);
        metrics.update(12);
        assert energy.fraction() == 1;
        assert bp.survivalMetrics.get(2).ratePerSecond == 0;
        var json = SaveDataJson.toJson(SaveMapper.document(state));
        metrics.configure(PlayerState.fromSave(SaveDataJson.fromJson(json)).player.survivalMetrics);
        assert metrics.get(ENERGY).value() == 77.5f && !metrics.get(ENERGY).enabled();

        var path = Files.createTempFile("player", ".json");
        try {
            var file = new FileHandle(path.toFile());
            Files.writeString(path, SaveDataJson.toJson(legacy));
            var editor = new EditorDocument(file, PlayerBlueprint.class);
            assert editor.root.getFloat("sprite_drop_px")==1f;
            editor.edit(editor.root.get("sprite_drop_px"), "0");
            var step = editor.root.get("step_up");
            assert step.getBoolean("enabled") && step.getFloat("max_height_percent")==50;
            editor.edit(step.get("max_height_percent"), "37.5");
            var list = editor.root.get("survival_metrics");
            var collection = editor.collection(list);
            var custom = collection.add(list, "heat");
            editor.indexChanges();
            editor.edit(custom.get("rate_per_second"), "-2.25");
            editor.edit(custom.get("red"), "42");
            collection.duplicate(custom);
            collection.move(list, 4, -1);
            editor.indexChanges();
            assert editor.identifier(list.get(3)).equals("heat_copy");
            editor.save();
            var saved = Files.readString(path);
            var loaded = SaveMapper.document(SaveDataJson.fromJson(saved), PlayerBlueprint.class);
            assert loaded.spriteDropPx==0f;
            assert loaded.stepUp.maxHeightPercent==37.5f;
            assert loaded.survivalMetrics.get(3).red == 42;
            assert loaded.survivalMetrics.get(4).ratePerSecond == -2.25f;
            editor.edit(custom.get("id"), LIFE);
            try {
                editor.save();
                throw new AssertionError("Duplicate ID accepted");
            } catch (IllegalArgumentException expected) {
                assert Files.readString(path).equals(saved);
            }
            while (list.size > 0) list.remove(0);
            editor.save();
            assert new EditorDocument(file, PlayerBlueprint.class).root.get("survival_metrics").size == 0;
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static void roomTransfers() throws Exception {
        var world = new WorldSave();
        for (int id : new int[]{77, 99}) {
            var room = new RoomState();
            room.name = "Room " + id;
            room.blueprintId = id;
            room.styles = new int[]{0};
            room.tileSize = 8;
            var grid = new int[1][20][24];
            grid[0][9][20] = 1;
            room.grid = GridChunks.compress(grid);
            var style = new GenerationStyle.Structure();
            var tile = new GenerationStyle.Tile();
            tile.id = 1;
            tile.objectType = "ENVIRONMENT";
            tile.category.add("ENVIRONMENT");
            tile.mask.add("ENTITIES");
            style.tiles.add(tile);
            room.addStyle(style);
            world.add(room);
        }
        var placement = new PlayerState();
        placement.player = new PlayerBlueprint();
        placement.player.scale = 1.5f;
        placement.player.width=19;
        placement.player.height=23;
        placement.x = 46;
        world.active().placements.add(SaveMapper.document(placement));
        var blueprint = world.active().toBlueprint();
        styleEdits(blueprint);
        var copy = new RoomState();
        copy.setBlueprint(blueprint);
        var player = PlayerState.fromSave(copy.placements.get(0));
        assert player.player.width==19 && player.player.height==23;
        assert player.x == 46 && player.player.scale == 1.5f;
        assert ((GenerationStyle.Structure)GenerationStyle.read(copy.generators.get(0))).tiles.get(0).red == 82;
        new EdgePassage(1, 3, 7).connect(world.room(1), world.room(2));
        var restored = SaveMapper.document(SaveMapper.document(world), WorldSave.class);
        var exits = restored.active().exits;
        assert exits.size() == 2;
        assert exits.get(0).y + exits.get(0).height == 9 * 8;
        assert exits.get(1).y == 10 * 8;
        assert restored.room(2).exits.get(0).targetRoom == 1;
        exits.get(0).targetSpawn = "missing";
        try {
            restored.validate();
            throw new AssertionError("Dangling spawn reference accepted");
        } catch (IllegalArgumentException expected) {
            assert expected.getMessage().contains("missing");
        }
    }
    private static void tileTools() {
        for (int size : new int[]{1,2,3,12,63,64}) {
            var brush=new TileEditor();
            int[][] cells=new int[70][70];
            brush.bind(cells,4);
            brush.size(size);
            for (int center : new int[]{0,35,69}) {
                var preview=brush.preview(center,center);
                assert preview.x()>=0 && preview.y()>=0;
                assert preview.x()+preview.width()<=70 && preview.y()+preview.height()<=70;
                if (center==35) assert preview.width()==size && preview.height()==size;
                brush.begin(center,center);
                assert brush.end();
                for (int y=0;y<70;y++) for (int x=0;x<70;x++) {
                    boolean painted=x>=preview.x() && x<preview.x()+preview.width()
                        && y>=preview.y() && y<preview.y()+preview.height();
                    assert cells[y][x]==(painted ? 4:0);
                }
                assert brush.history(false);
            }
        }
        var editor=new TileEditor();
        int[][] grid=new int[8][10];
        editor.bind(grid,3);
        editor.begin(1,1);
        assert editor.end() && grid[1][1]==3 && grid[1][2]==0;
        editor.size(3);
        editor.begin(0,0);
        editor.end();
        assert grid[0][0]==3 && grid[0][1]==3 && grid[0][2]==0;
        editor.size(1);
        editor.tool(Tool.LINE);
        editor.begin(4,0);
        editor.drag(4,7);
        editor.end();
        editor.tool(Tool.BUCKET);
        editor.begin(3,0);
        editor.end();
        assert grid[7][3]==3 && grid[7][5]==0;
        editor.tool(Tool.BUCKET_ERASER);
        editor.begin(0,0);
        editor.end();
        assert grid[7][4]==0;
        assert editor.history(false) && grid[7][4]==3;
        assert editor.history(true) && grid[7][4]==0;
        editor.tool(Tool.BOX);
        editor.begin(1,1);
        editor.drag(2,2);
        editor.end();
        editor.tool(Tool.SELECT);
        editor.begin(1,1);
        editor.drag(2,2);
        editor.end();
        editor.copy();
        editor.begin(1,1);
        editor.drag(2,2);
        editor.end();
        assert grid[1][1]==0 && grid[2][2]==3 && grid[3][3]==3;
        assert editor.replaceSelection(true) && grid[3][3]==0;
        editor.tool(Tool.PASTE);
        editor.begin(9,7);
        editor.end();
        assert grid[7][9]==3;
        var other=new int[8][5];
        editor.bind(other,2);
        editor.tool(Tool.BRUSH);
        editor.begin(0,0);
        editor.drag(4,0);
        editor.end();
        assert other[0][2]==2 && grid[0][2]==0;
        editor.tool(Tool.ERASER);
        editor.begin(2,0);
        editor.end();
        assert other[0][2]==0 && other[0][3]==2;
    }

    private static void styleEdits(RoomBlueprint blueprint) throws Exception {
        var path=Files.createTempFile("room-styles",".json");
        try {
            Files.writeString(path,SaveDataJson.toJson(SaveMapper.document(blueprint)));
            var document=new EditorDocument(new FileHandle(path.toFile()),RoomBlueprint.class);
            document.openRoom(document.root);
            var scene=document.scene;
            var edits=new StyleEdits(scene);
            var structure=edits.palette.create(false,edits.palette.nextStyle(),edits.palette.nextId());
            var original=structure.get("tiles").child;
            var tile=edits.palette.addTile(structure,67);
            int a=scene.addLayer(structure,false), b=scene.addLayer(structure,false);
            scene.cells[a][1][2]=scene.cells[b][3][4]=67;
            edits.renumber(structure,21);
            edits.renumberTile(structure,tile,92);
            assert scene.styles[a]==21 && scene.styles[b]==21 && edits.usage(structure,92)==2;
            try {
                edits.renumberTile(structure,tile,original.getInt("id"));
                throw new AssertionError("Duplicate tile accepted");
            } catch (IllegalArgumentException expected) {
                assert edits.usage(structure,92)==2;
            }
            var isolated=edits.removeLocalTile(a,tile,original.getInt("id"));
            assert scene.cells[b][3][4]==92 && scene.generator(b)==structure;
            assert scene.generator(a)==isolated && isolated!=structure && scene.cells[a][1][2]==original.getInt("id");
            int c=scene.addLayer(structure);
            assert scene.styles[c]!=scene.styles[b] && scene.generator(c).get("tiles").child.getInt("id")!=original.getInt("id");
            scene.removeLayer(c);
            var liquid=edits.palette.create(true,7,67);
            assert edits.bind(b,liquid,false)==1 && scene.styles[b]==21;
            edits.bind(b,liquid,true);
            assert scene.cells[b][3][4]==0;
            scene.cells[b][2][2]=67;
            edits.removeStyle(isolated);
            assert scene.styles[a]==-1 && scene.cells[a][1][2]==0 && scene.cells[b][2][2]==67;
            scene.removeLayer(a);
            assert scene.cells[a][2][2]==67 && scene.generator(a)==liquid;
            assert scene.cells[0][9][20]==1;
            document.save();
            var reopened=new EditorDocument(new FileHandle(path.toFile()),RoomBlueprint.class);
            reopened.openRoom(reopened.root);
            assert reopened.scene.cells[a][2][2]==67 && reopened.scene.styles[a]==7;
            assert reopened.scene.cells[0][9][20]==1;
        } finally {
            Files.deleteIfExists(path);
        }
    }
}

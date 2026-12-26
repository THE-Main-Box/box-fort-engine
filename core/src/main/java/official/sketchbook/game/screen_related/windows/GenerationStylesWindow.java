package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.RoomScene;
import official.sketchbook.game.serialization.editor.tiles.StyleEdits;

import java.util.function.Consumer;

/** Structural edits are staged in the inspector document until Save. */
final class GenerationStylesWindow extends EditorPopup {
    private final RoomScene scene;
    private final StyleEdits edits;
    private final InspectorWindow inspector;
    private final Consumer<JsonValue> commit;

    GenerationStylesWindow(Skin skin,InspectorWindow inspector,Consumer<JsonValue> commit) {
        super("Generation styles",skin);
        this.inspector=inspector;
        this.commit=commit;
        scene=inspector.document().scene;
        edits=new StyleEdits(scene);
        home();
    }

    private String title(JsonValue g) {
        return "#"+g.getInt("style")+"   "+(g.has("tiles") ? "Structure   /   "+g.get("tiles").size+" tiles"
            : "Liquid   /   "+g.getString("name"));
    }

    private TextField number(String name) {
        var style=new TextField.TextFieldStyle();
        style.font=skin.get(TextButton.TextButtonStyle.class).font;
        style.fontColor=Color.WHITE;
        style.messageFontColor=Color.GRAY;
        style.background=skin.newDrawable("pixel",Color.valueOf("171D23"));
        style.cursor=skin.newDrawable("pixel",Color.WHITE);
        style.selection=skin.newDrawable("pixel",Color.SLATE);
        var field=new TextField("",style);
        field.setTextFieldFilter(new TextField.TextFieldFilter.DigitsOnlyFilter());
        field.setMessageText("Auto");
        field.setName(name);
        var row=new Table();
        row.add(label(name)).width(140);
        row.add(field).growX().height(30);
        rows.add(row).row();
        return field;
    }

    private static int read(TextField input,int fallback) {
        if (input.getText().isBlank()) return fallback;
        try { return Integer.parseInt(input.getText()); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException("Invalid ID"); }
    }

    private void home() {
        clearRows();
        rows.add(label("NEW STYLE    /    Leave IDs blank for automatic values")).row();
        var style=number("Style ID");
        var tile=number("First tile ID");
        var automatic=new TextButton("Create matching layer: OFF",skin);
        automatic.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ChangeListener() {
            @Override public void changed(ChangeEvent event,com.badlogic.gdx.scenes.scene2d.Actor actor) {
                automatic.setText("Create matching layer: "+(automatic.isChecked()?"ON":"OFF"));
            }
        });
        rows.add(automatic).height(28).row();
        for (boolean liquid:new boolean[]{false,true}) {
            String kind=liquid ? "Liquid" : "Structure";
            option("+ "+kind,()->{
                if (automatic.isChecked()) scene.checkLayerCapacity();
                var g=edits.palette.create(liquid,read(style,edits.palette.nextStyle()),read(tile,edits.palette.nextId()));
                if (automatic.isChecked()) scene.addLayer(g,false);
                commit.accept(g);
                detail(g);
            });
        }
        rows.add(label("STYLES    /    Edit tiles and layer assignments")).row();
        for (var g:edits.generators) option(title(g),()->detail(g));
        rows.add(label("LAYERS    /    Change style")).row();
        for (int z=0;z<scene.styles.length;z++) {
            int index=z;
            var g=scene.generator(z);
            option("L"+z+"   "+(g==null ? "Disabled" : title(g)),()->{
                clearRows();
                option("< Styles",this::home);
                if (scene.styles.length>1) option("Remove layer L"+index+"...",()->confirmLayer(index));
                for (var target:edits.generators)
                    option("L"+index+"   >   "+title(target),()->assign(index,target));
            });
        }
    }

    void confirmLayer(int layer) {
        clearRows();
        option("< Cancel",()->hide(null));
        rows.add(label("Delete L"+layer+" and its cells? Other layers keep their tiles.")).row();
        option("Delete L"+layer,()->{
            scene.removeLayer(layer);
            commit.accept(scene.room);
            hide(null);
        });
    }

    private void inspect(JsonValue item) {
        hide(null);
        inspector.inspect("Generation styles",item);
    }

    private void detail(JsonValue g) {
        clearRows();
        option("< Styles",this::home);
        rows.add(label(title(g))).row();
        option("Edit properties",()->inspect(g));
        option("+ Independent layer",()->{
            int z=scene.addLayer(g);
            commit.accept(scene.generator(z));
            home();
            status.setText("Added layer L"+z);
        });
        var style=number("New style ID");
        option("Change style ID and all references",()->{
            edits.renumber(g,read(style,edits.palette.nextStyle()));
            commit.accept(g);
            detail(g);
        });
        if (g.has("tiles")) {
            var id=number("Tile ID");
            option("+ Tile",()->{
                var added=edits.palette.addTile(g,read(id,edits.palette.nextId()));
                commit.accept(added);
                tile(g,added);
            });
            for (var t:g.get("tiles")) option("Tile "+t.getInt("id")+"   /   "+t.getString("object_type"),()->tile(g,t));
        } else option("Liquid tile "+g.getInt("tile_id"),()->tile(g,g));
        if (edits.shared(g)) {
            rows.add(label("Shared style. Choose one layer to remove.")).row();
            for (int z=0;z<scene.styles.length;z++) if (scene.generator(z)==g) {
                int index=z;
                option("Remove layer L"+index+"...",()->confirmLayer(index));
            }
            return;
        }
        option("Remove style...",()->{
            clearRows();
            option("< Cancel",()->detail(g));
            var layers=new java.util.StringJoiner(", ");
            for (int i=0;i<scene.styles.length;i++) if (scene.generator(i)==g) layers.add("L"+i);
            var warning=label("Remove "+title(g)+"? Clear "+edits.usage(g,0)+" cells. Disabled layers: "
                +(layers.length()==0 ? "none" : layers.toString()));
            warning.setEllipsis(false);
            warning.setWrap(true);
            rows.add(warning).row();
            option("Confirm removal",()->{
                edits.removeStyle(g);
                commit.accept(scene.room);
                home();
            });
        });
    }

    private void tile(JsonValue g, JsonValue t) {
        clearRows();
        option("< "+title(g),()->detail(g));
        int old=t.getInt(t==g?"tile_id":"id");
        rows.add(label("Tile "+old+"   /   "+edits.usage(g,old)+" cells across all linked layers")).row();
        option("Edit properties",()->inspect(t));
        var id=number("New tile ID");
        option("Change tile ID and all references",()->{
            edits.renumberTile(g,t,read(id,edits.palette.nextId()));
            commit.accept(t);
            tile(g,t);
        });
        if (g==t) {
            rows.add(label("A liquid requires one tile. Remove its style to delete it.")).row();
            return;
        }
        if (!edits.shared(g)) option("Remove tile...",()->confirmRemoval(g,t,-1));
        else for (int z=0;z<scene.styles.length;z++) if (scene.generator(z)==g) {
            int layer=z;
            option("Remove from L"+layer+"...",()->confirmRemoval(g,t,layer));
        }
    }

    void confirmRemoval(JsonValue g,JsonValue t,int layer) {
        clearRows();
        int id=t.getInt("id");
        option("< Cancel",()->hide(null));
        rows.add(label("Remove tile "+id+" from style #"+g.getInt("style")+"?")).row();
        var layers=new java.util.StringJoiner(", ");
        for (int i=0;i<scene.styles.length;i++) if (scene.generator(i)==g && (layer<0 || i==layer)) layers.add("L"+i);
        int count=0;
        if (layer<0) count=edits.usage(g,id);
        else for (var row:scene.cells[layer]) for (int cell:row) if (cell==id) count++;
        var info=label("Layers: "+(layers.length()==0 ? "none" : layers.toString())
            +"   /   "+count+" affected cells");
        info.setEllipsis(false);
        info.setWrap(true);
        rows.add(info).row();
        option("Remove and clear cells",()->remove(g,t,0,layer));
        for (var other:g.get("tiles")) if (other!=t)
            option("Remove and replace with tile "+other.getInt("id"),()->remove(g,t,other.getInt("id"),layer));
    }

    private void remove(JsonValue g,JsonValue t,int replacement,int layer) {
        if (layer<0) edits.removeTile(g,t,replacement);
        else g=edits.removeLocalTile(layer,t,replacement);
        commit.accept(g);
        hide(null);
    }

    private void assign(int layer,JsonValue g) {
        int count=edits.bind(layer,g,false);
        clearRows();
        option("< Cancel",this::home);
        rows.add(label("L"+layer+"   /   "+title(g))).row();
        option("Apply and clear "+count+" incompatible cells",()->{
            edits.bind(layer,g,true);
            commit.accept(g);
            home();
        });
    }
}

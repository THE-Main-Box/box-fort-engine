package official.sketchbook.game.screen_related.windows;

import official.sketchbook.game.serialization.editor.tiles.StyleEdits;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.*;
import official.sketchbook.game.serialization.editor.RoomScene;
import official.sketchbook.game.util.path.SerializationPaths;
import static official.sketchbook.game.util.path.SerializationPaths.Blueprints.*;

public final class RoomWindow extends Table {
    private final Table tools = new Table();
    private final InspectorWindow inspector;
    private final Skin skin;
    private final Label status;
    private final TileToolbar toolbar;
    private final RoomCanvas canvas;
    private final Runnable refresh;
    private GenerationStylesWindow styles;
    private RoomScene scene;

    public RoomWindow(Skin skin, InspectorWindow inspector, Runnable refresh) {
        this.skin=skin;
        this.inspector=inspector;
        this.refresh=refresh;
        canvas=new RoomCanvas(skin.get("pixel",Texture.class),inspector);
        tools.top().left();
        var scroll=new ScrollPane(tools,new ScrollPane.ScrollPaneStyle());
        scroll.setScrollingDisabled(true,false);
        scroll.setFadeScrollBars(false);
        scroll.getStyle().vScrollKnob=skin.newDrawable("pixel",Color.GRAY);
        status=label("");
        status.setEllipsis(true);
        toolbar=new TileToolbar(skin,canvas,inspector,status);
        var strip=new ScrollPane(toolbar,new ScrollPane.ScrollPaneStyle());
        strip.setScrollingDisabled(false,true);
        strip.setFadeScrollBars(false);
        strip.getStyle().hScrollKnob=skin.newDrawable("pixel",Color.GRAY);
        add(strip).growX().minWidth(0).height(94).row();
        var layout = new Table();
        layout.add(scroll).width(139).growY();
        layout.add(canvas).grow().minSize(0);
        add(layout).grow().minSize(0).row();
        add(status).growX().minWidth(0).pad(5);
    }

    private Label label(String text) {
        return new Label(text,new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font,Color.SKY));
    }

    private void heading(String text) { tools.add(label(text)).left().pad(5).row(); }

    private TextButton option(String text,Runnable action) {
        var button=makeButton(text,action);
        tools.add(button).width(128).height(27).pad(1).row();
        return button;
    }

    private TextButton makeButton(String text,Runnable action) {
        var button=new TextButton(text,skin);
        button.getLabel().setEllipsis(true);
        button.setProgrammaticChangeEvents(false);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                button.setChecked(false);
                if (!inspector.canEdit()) return;
                try { action.run(); }
                catch (RuntimeException error) { status.setText(error.getMessage()); }
            }
        });
        return button;
    }

    public Runnable showObjects;

    public void selectMember(JsonValue node) {
        if (scene==null || !inspector.canEdit()) return;
        if (scene.isolated!=null) leaveIsolation();
        canvas.painting=false;
        toolbar.update();
        canvas.selected=node;
        canvas.focus(node);
        if (node.has("submarine")) inspector.openSubmarine(node.get("submarine"));
        else inspector.inspect("Room object",node);
    }

    public boolean sync() {
        var doc=inspector.document();
        var next=doc==null ? null:doc.scene;
        boolean changed=scene!=next;
        scene=next;
        if (scene==null && !changed) return false;
        if (scene!=null && scene.room.has("tile_size") && scene.room.getInt("tile_size")>0)
            scene.tile=scene.room.getInt("tile_size");
        if (scene==null || scene.isolated==null) canvas.bind(scene);
        if (scene==null || scene.isolated!=null) return false;
        if (changed) status.setText("Drag to move   /   Ctrl+click component   /   Wheel zoom   /   Right drag pan");
        if (changed) toolbar.resetTile();
        else toolbar.update();
        tools.clearChildren();
        option("Styles / Tiles",this::openStyles);
        heading("ROOM   "+scene.width+" × "+scene.height);
        option("Select / Move",()->{
            canvas.painting=false;
            toolbar.update();
            status.setText("Select & drag   /   Wheel zoom   /   Right drag pan");
        });
        option("Fit",canvas::fit);
        if (scene.room.has("tile_size")) option("Objects",showObjects);
        option("Room data",()->inspector.inspect("Room",scene.room));
        if (scene.room.has("grid_width")) option("Apply size",()->{
            scene.resize();
            canvas.editor.reset();
            canvas.fit();
            inspector.edited(scene.room);
        });
        option("Isolate",()->{
            var obj=canvas.selected;
            if (obj==null) {status.setText("Select an object");return;}
            if (obj.has("submarine")) inspector.openSubmarine(obj.get("submarine"));
            else inspector.inspect("Object",obj.has("player")?obj.get("player"):obj);
        });
        option("Remove",this::removeSelected);
        heading("ADD OBJECT");
        for (String folder : new String[]{BP_ENTITIES,Vehicles.BP_SUB}) {
            for (var file:Gdx.files.external(SerializationPaths.ROOT+folder).list(".json")) {
                if (file.isDirectory()) continue;
                option("+ "+file.nameWithoutExtension(),()->{
                    var item=scene.add(file,canvas.centerX(),canvas.centerY());
                    selectNew(item);
                });
            }
        }
        option("+ Spawn",()->addNative("spawn_points","spawn"));
        option("+ Exit",()->addNative("exits","exit"));
        for (int z=0;z<scene.cells.length;z++) {
            int layer=z;
            var generator=scene.generator(z);
            if (scene.styles.length>1) option("Delete L"+layer+"...",()->openStyles(null,layer));
            if (generator==null) continue;
            heading("L"+z+"   "+(generator.has("tiles")?"TILES":"LIQUID"));
            if (generator.has("tiles")) {
                for (var tile:generator.get("tiles")) swatch(layer,tile,tile.getInt("id"));
                option("+ Tile",()->{
                    var edits=new StyleEdits(scene);
                    var tile=edits.palette.addTile(edits.localStructure(layer));
                    inspector.edited(tile);
                    toolbar.choose(layer,tile);
                });
            } else swatch(layer,generator,generator.getInt("tile_id"));
        }
        heading("ADD LAYER");
        for (var g:scene.room.get("generators")) {
            boolean solid=g.has("tiles");
            option("+ "+(solid?"Structure ": "Liquid ")+g.getInt("style"),()->{
                int z=scene.addLayer(g);
                var generator=scene.generator(z);
                var tile=solid ? generator.get("tiles").child : generator;
                inspector.edited(generator);
                if (tile!=null) toolbar.choose(z,tile);
            });
        }
        heading("HIERARCHY");
        for (var v:scene.objects()) {
            String name=v.has("player")?"Player":v.has("submarine")?v.get("submarine").getString("tag","Sub"):v.getString("id","");
            option(name,()->{
                canvas.painting=false;
                toolbar.update();
                canvas.selected=v;
                canvas.focus(v);
                inspector.inspect(name,v);
            });
        }
        return true;
    }

    private void openStyles() {
        openStyles(null,-1);
    }

    private void openStyles(JsonValue tile,int layer) {
        if (!inspector.canEdit()) return;
        styles=new GenerationStylesWindow(skin,inspector,item->{
            canvas.painting=false;
            canvas.layer=Math.min(canvas.layer,scene.styles.length-1);
            canvas.solo=false;
            canvas.editor.reset();
            toolbar.resetTile();
            inspector.edited(item);
            status.setText("Styles changed   /   Save to commit or Revert to cancel");
        });
        if (tile!=null) styles.confirmRemoval(tile.parent.parent,tile,layer);
        else if (layer>=0) styles.confirmLayer(layer);
        styles.open(getStage());
    }

    public boolean modal() { return styles!=null && styles.getStage()!=null; }
    public void closePopup() { if (modal()) styles.hide(null); styles=null; }

    private void swatch(int layer,JsonValue tile,int id) {
        var button=makeButton("L"+layer+"  /  "+id,()->{
            toolbar.choose(layer,tile);
            inspector.inspect("Layer "+layer,tile);
        });
        if (tile.has("tile_id")) tools.add(button).width(128).height(27).pad(1).row();
        else {
            var row=new Table();
            row.add(button).width(91).height(27);
            var delete=makeButton("Del",()->openStyles(tile,layer));
            delete.getLabel().setColor(Color.SALMON);
            row.add(delete).width(36).height(27).padLeft(1);
            tools.add(row).width(128).pad(1).row();
        }
        var chip=new Image(skin.getDrawable("pixel"));
        chip.setColor(TilePreview.color(tile,new Color()));
        button.add(chip).size(16).padRight(4);
    }

    public boolean shortcut(int key,boolean ctrl) {
        if (key==com.badlogic.gdx.Input.Keys.FORWARD_DEL && canvas.painting
            && canvas.editor.selection()==null && inspector.canEdit()) {
            var tile=toolbar.currentTile();
            if (tile!=null && !tile.has("tile_id")) openStyles(tile,canvas.layer);
            else status.setText("Use Styles / Tiles to remove the liquid style");
            return true;
        }
        return toolbar.shortcut(key,ctrl);
    }

    private void addNative(String key,String name) {
        var list=scene.room.get(key);
        var item=inspector.document().collection(list).add(list,name);
        selectNew(item);
    }

    private void selectNew(JsonValue item) {
        canvas.position(item,canvas.centerX(),canvas.centerY());
        canvas.selected=item;
        canvas.painting=false;
        inspector.edited(item);
        status.setText("Drag to move   /   Isolate to edit");
    }

    public boolean hasSelection() { return canvas.selected != null && !canvas.painting; }

    public void removeSelected() {
        if (!hasSelection() || !inspector.canEdit()) {
            status.setText("Select an object to remove");
            return;
        }
        boolean linked = canvas.selected.parent == null;
        scene.remove(canvas.selected);
        canvas.selected=null;
        inspector.edited(scene.room);
        status.setText(linked ? "Save to move file to Trash   /   Revert to cancel" : "Removed   /   Revert to cancel");
    }

    public void refreshFont() {
        var font = skin.get(TextButton.TextButtonStyle.class).font;
        if (status.getStyle().font == font) return;
        status.setStyle(new Label.LabelStyle(font,Color.SKY));
        sync();
    }

    public void dispose() { closePopup(); canvas.bind(null); }

    public boolean leaveIsolation() {
        if (scene==null || scene.isolated==null || !inspector.canEdit()) return false;
        scene.isolated=null;
        inspector.inspect("Room",scene.room);
        refresh.run();
        return true;
    }
}

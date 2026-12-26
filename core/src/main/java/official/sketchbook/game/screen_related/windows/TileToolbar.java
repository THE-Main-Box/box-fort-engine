package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.tiles.TileEditor.Tool;

import java.util.EnumMap;

/** Draw controls shared by structure and liquid layers. */
final class TileToolbar extends Table {
    private final RoomCanvas canvas;
    private final InspectorWindow inspector;
    private final Skin skin;
    private final Label status;
    private final EnumMap<Tool,TextButton> tools=new EnumMap<>(Tool.class);
    private final TextButton solo,smaller,larger;
    private final Label sizeHint;
    private final TextField size;
    private JsonValue tile;

    TileToolbar(Skin skin,RoomCanvas canvas,InspectorWindow inspector,Label status) {
        this.skin=skin;
        this.canvas=canvas;
        this.inspector=inspector;
        this.status=status;
        defaults().height(27).pad(1);
        tool(Tool.BRUSH,"Brush");
        tool(Tool.ERASER,"Eraser");
        tool(Tool.BUCKET,"Bucket");
        tool(Tool.BUCKET_ERASER,"Bucket erase");
        tool(Tool.LINE,"Line");
        tool(Tool.BOX,"Box");
        tool(Tool.SELECT,"Select tiles");
        row();
        button("Undo",()->history(false));
        button("Redo",()->history(true));
        button("Copy",()->canvas.editor.copy());
        tool(Tool.PASTE,"Paste");
        button("Fill",()->replace(false));
        button("Clear",()->replace(true));
        solo=button("Solo",()->{canvas.solo=!canvas.solo;update();});
        row();
        smaller=button("-",()->resize(-1));
        size=sizeInput();
        add(size).width(64);
        larger=button("+",()->resize(1));
        sizeHint=new Label("Brush size (1-64)",
            new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font,Color.SKY));
        sizeHint.setEllipsis(true);
        add(sizeHint).colspan(4).growX();
        canvas.resizeBrush=this::resize;
        update();
    }

    private TextField sizeInput() {
        var style=new TextField.TextFieldStyle();
        style.font=skin.get(TextButton.TextButtonStyle.class).font;
        style.fontColor=Color.WHITE;
        style.background=skin.newDrawable("pixel",Color.valueOf("171D23"));
        style.cursor=skin.newDrawable("pixel",Color.WHITE);
        style.selection=skin.newDrawable("pixel",Color.SLATE);
        var input=new TextField("1",style);
        input.setName("brush_size");
        input.setAlignment(Align.center);
        input.setMaxLength(2);
        input.setTextFieldFilter(new TextField.TextFieldFilter.DigitsOnlyFilter());
        input.setProgrammaticChangeEvents(false);
        input.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event,Actor actor) {
                if (input.getText().isEmpty()) return;
                canvas.editor.size(Integer.parseInt(input.getText()));
                describe();
            }
        });
        input.addListener(new FocusListener() {
            @Override public void keyboardFocusChanged(FocusEvent event,Actor actor,boolean focused) {
                if (!focused) update();
            }
        });
        return input;
    }

    private TextButton button(String title,Runnable action) {
        var b=new TextButton(title,skin);
        b.setProgrammaticChangeEvents(false);
        b.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event,Actor actor) {
                b.setChecked(false);
                if (!inspector.canEdit()) return;
                try { action.run(); }
                catch (IllegalArgumentException ex) { status.setText(ex.getMessage()); }
            }
        });
        add(b).minWidth(46).growX();
        return b;
    }

    private void tool(Tool tool,String name) {
        tools.put(tool,button(name,()->use(tool)));
    }

    void choose(int layer,JsonValue value) {
        canvas.layer=layer;
        tile=value;
        canvas.editor.bind(canvas.scene.cells[layer],value.getInt(value.has("tile_id")?"tile_id":"id"));
        use(canvas.painting ? canvas.editor.tool() : Tool.BRUSH);
    }

    JsonValue currentTile() { return tile; }

    void resetTile() {
        tile=null;
        update();
    }

    void update() {
        int n=canvas.editor.size();
        size.setText(Integer.toString(n));
        boolean enabled=!canvas.painting || canvas.editor.usesSize();
        size.setDisabled(!enabled);
        smaller.setDisabled(!enabled || n==1);
        larger.setDisabled(!enabled || n==64);
        sizeHint.setText(enabled ? "Brush size (1-64)" : "Size only applies to Brush, Eraser and Line");
        solo.setChecked(canvas.solo);
        tools.forEach((tool,b)->b.setChecked(canvas.painting && canvas.editor.tool()==tool));
        if (!canvas.painting || tile==null) return;
        int id=tile.getInt(tile.has("tile_id")?"tile_id":"id");
        canvas.editor.bind(canvas.scene.cells[canvas.layer],id);
        describe();
    }

    private void describe() {
        int n=canvas.editor.size();
        if (!canvas.painting || tile==null) {
            status.setText("Brush size: "+n+" × "+n+"   /   Choose a tile");
            return;
        }
        int id=tile.getInt(tile.has("tile_id")?"tile_id":"id");
        String dimensions=canvas.editor.usesSize() ? "   /   "+n+" × "+n+"   [ ] or Shift + wheel" : "";
        status.setText("L"+canvas.layer+"  /  Tile "+id+"  /  "+canvas.editor.tool().name().replace('_',' ')+dimensions);
    }

    private void use(Tool tool) {
        if (tile==null) throw new IllegalArgumentException("Choose a layer and tile first");
        canvas.editor.tool(tool);
        canvas.painting=true;
        canvas.selected=null;
        update();
    }

    private void resize(int delta) {
        if (canvas.painting && !canvas.editor.usesSize()) return;
        canvas.editor.size(canvas.editor.size()+delta);
        update();
        describe();
    }

    private void history(boolean forward) {
        if (canvas.editor.history(forward)) canvas.tilesChanged();
    }

    private void replace(boolean erase) {
        if (!canvas.painting || canvas.editor.selection()==null) throw new IllegalArgumentException("Select tiles first");
        if (canvas.editor.replaceSelection(erase)) canvas.tilesChanged();
    }

    boolean shortcut(int key,boolean ctrl) {
        if (!inspector.canEdit()) return false;
        if (key==Keys.LEFT_BRACKET || key==Keys.RIGHT_BRACKET) {
            resize(key==Keys.LEFT_BRACKET?-1:1);
            return true;
        }
        if (!canvas.painting) return false;
        try {
            if (ctrl && (key==Keys.Z || key==Keys.Y)) history(key==Keys.Y);
            else if (ctrl && key==Keys.C) canvas.editor.copy();
            else if (ctrl && key==Keys.V) use(Tool.PASTE);
            else if (key==Keys.FORWARD_DEL) replace(true);
            else return false;
        } catch (IllegalArgumentException ex) { status.setText(ex.getMessage()); }
        return true;
    }
}

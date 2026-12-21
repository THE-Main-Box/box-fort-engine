package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.game.serialization.editor.SubmarineEdits;
import official.sketchbook.game.serialization.editor.TileLibrary;
import official.sketchbook.game.serialization.editor.TileLibrary.Sheet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.function.Consumer;

final class TilesetWindow extends EditorPopup {
    private final JsonValue submarine, selection;
    private final Consumer<JsonValue> attach;
    private final TextField.TextFieldStyle inputs = new TextField.TextFieldStyle();

    TilesetWindow(Skin skin, JsonValue submarine, JsonValue selection, Consumer<JsonValue> attach) {
        super("Images  /  Tilesets",skin);
        this.submarine = submarine;
        this.selection = selection;
        this.attach = attach;
        inputs.font = skin.get(TextButton.TextButtonStyle.class).font;
        inputs.fontColor = Color.WHITE;
        inputs.background = skin.newDrawable("pixel", Color.valueOf("181A20"));
        inputs.cursor = skin.newDrawable("pixel",Color.WHITE);
        inputs.selection = skin.newDrawable("pixel",Color.SLATE);
        inputs.focusedBackground = skin.newDrawable("pixel",Color.valueOf("30455B"));
        library();
    }

    private void library() {
        clearRows();
        option("+ Pack images into sheet", this::packImages);
        rows.add(label("Saved tilesets")).row();
        for (var file : TileLibrary.sets()) option(file.nameWithoutExtension(), () -> {
            var sheet = TileLibrary.read(file);
            preview(sheet, file.nameWithoutExtension());
        });
        rows.add(label("Project assets and dws_files/images/")).row();
        for (String key : TileLibrary.images()) option(key, () -> {
            var texture = texture(key);
            preview(new Sheet(key,Math.min(16,texture.getWidth()),Math.min(16,texture.getHeight())), "tiles");
        });
    }

    private Texture texture(String key) {
        var texture = BlueprintImages.get(key);
        if (texture == null) throw new IllegalArgumentException("Image unavailable");
        return texture;
    }

    private TextField field(Table line, String name, String value) {
        var field = new TextField(value,inputs);
        field.setName(name);
        line.add(label(name)).pad(4);
        line.add(field).growX().minWidth(0).height(26);
        return field;
    }

    private void packImages() {
        clearRows();
        option("< Library",this::library);
        var line = new Table();
        var name = field(line,"Name","sheet");
        var columns = field(line,"Columns","4");
        line.row();
        var width = field(line,"Width","32");
        var height = field(line,"Height","32");
        rows.add(line).row();
        var assets = new ArrayList<String>();
        option("Create PNG sheet", () -> preview(TileLibrary.pack(name.getText(),assets,
            Integer.parseInt(width.getText()),Integer.parseInt(height.getText()),Integer.parseInt(columns.getText())),name.getText()));
        rows.add(label("Select in order. Images are scaled to the cell size.")).row();
        for (String key : TileLibrary.images()) {
            var choice = new TextButton(key,skin);
            choice.getLabel().setEllipsis(true);
            choice.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ChangeListener() {
                @Override public void changed(ChangeEvent event, Actor actor) {
                    if (choice.isChecked()) assets.add(key); else assets.remove(key);
                    status.setText(assets.size()+" selected");
                }
            });
            rows.add(choice).height(26).row();
        }
    }

    private void preview(Sheet sheet, String initial) {
        var texture = texture(sheet.asset());
        if (sheet.width()>texture.getWidth() || sheet.height()>texture.getHeight())
            throw new IllegalArgumentException("Tile bigger than image");
        clearRows();
        option("< Library",this::library);
        rows.add(label(sheet.asset()+"    "+texture.getWidth()+" x "+texture.getHeight())).row();
        var line = new Table();
        var width = field(line,"Width",""+sheet.width());
        var height = field(line,"Height",""+sheet.height());
        var name = new TextField(initial,inputs);
        line.add(action("Apply grid", () -> preview(new Sheet(sheet.asset(), Integer.parseInt(width.getText()),
            Integer.parseInt(height.getText())),name.getText()))).height(26).padLeft(4);
        rows.add(line).row();
        rows.add(new SheetView(texture,sheet)).height(192).row();
        var footer = new Table();
        footer.add(name).growX().minWidth(0).height(26);
        footer.add(action("Save tileset", () -> {
            try {
                var updated = new Sheet(sheet.asset(),Integer.parseInt(width.getText()),Integer.parseInt(height.getText()));
                if (!updated.equals(sheet)) throw new IllegalArgumentException("Apply grid before saving");
                TileLibrary.save(name.getText(),updated);
                status.setText("Tileset saved");
            } catch (IOException error) { status.setText(error.getMessage()); }
        })).size(130,26);
        rows.add(footer).row();
        option("Attach whole image", () -> destination(new Sheet(sheet.asset(),texture.getWidth(),texture.getHeight()).sprite(-1,-1)));
        status.setText("Click a grid cell to attach one tile");
    }

    private void destination(JsonValue sprite) {
        clearRows();
        var selectedPart = SubmarineEdits.ancestor(selection,"part_list");
        rows.add(label("Attach relative to")).row();
        int i=0;
        if (submarine.has("nodes")) for (var node : submarine.get("nodes")) {
            String title = node.getString("id","Node "+(++i));
            option(title, () -> finish(node,sprite));
            if (node.has("part_list")) for (var part : node.get("part_list")) {
                String path = title+" / "+part.getString("tag")+" #"+part.getInt("id");
                option(path+(part==selectedPart ? "   (selected)" : ""), () -> finish(part,sprite));
            }
        }
        if (i==0) status.setText("Add a node first");
    }

    private void finish(JsonValue owner, JsonValue sprite) {
        attach.accept(SubmarineEdits.append(owner,"images",sprite));
        hide(null);
    }

    private final class SheetView extends Actor {
        private final Sheet sheet;
        private final Texture texture;
        private float scale, left, bottom;
        SheetView(Texture texture, Sheet sheet) {
            this.texture = texture;
            this.sheet = sheet;
            addListener(new ClickListener() {
                @Override public void clicked(InputEvent event, float x, float y) {
                    float u = (x-left)/scale, v = texture.getHeight()-(y-bottom)/scale;
                    int col = (int)(u/sheet.width()), row = (int)(v/sheet.height());
                    if (u>=0 && v>=0 && col<texture.getWidth()/sheet.width() && row<texture.getHeight()/sheet.height())
                        destination(sheet.sprite(col,row));
                }
            });
        }

        @Override public void draw(Batch batch, float alpha) {
            scale = Math.min(getWidth()/texture.getWidth(),getHeight()/texture.getHeight());
            if (scale <= 0) return;
            float w=texture.getWidth()*scale, h=texture.getHeight()*scale;
            left=(getWidth()-w)/2;
            bottom=(getHeight()-h)/2;
            float x=getX()+left, y=getY()+bottom;
            float old=batch.getPackedColor();
            batch.setColor(Color.WHITE);
            batch.draw(texture,x,y,w,h);
            var pixel=skin.get("pixel",Texture.class);
            batch.setColor(.35f,.85f,1,.7f);
            for (int i=0; i<=texture.getWidth()/sheet.width(); i++)
                batch.draw(pixel,x+i*sheet.width()*scale,y,1,h);
            for (int j=0; j<=texture.getHeight()/sheet.height(); j++)
                batch.draw(pixel,x,y+h-j*sheet.height()*scale,w,1);
            batch.setPackedColor(old);
        }
    }
}

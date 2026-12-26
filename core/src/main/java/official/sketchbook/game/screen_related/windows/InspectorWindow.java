package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.screen_related.utils.DockedWindow;
import official.sketchbook.game.screen_related.utils.RotationHandle;
import official.sketchbook.engine.world_gen.blueprint.FixtureGeometry;
import official.sketchbook.game.serialization.editor.EditorCollection;
import official.sketchbook.game.serialization.editor.EditorDocument;
import official.sketchbook.game.serialization.editor.EnumCatalog;
import official.sketchbook.game.util.path.SerializationPaths;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

public final class InspectorWindow extends DockedWindow {
    private record Page(String title, JsonValue node) {}
    private final ArrayDeque<Page> pages = new ArrayDeque<>();
    private final EnumCatalog enums = new EnumCatalog();
    private final Skin skin;
    private final Table rows = new Table();
    private final ScrollPane scroll = new ScrollPane(rows, new ScrollPane.ScrollPaneStyle());
    private final Label.LabelStyle labels;
    private final TextField.TextFieldStyle inputs = new TextField.TextFieldStyle();
    private final Label status;
    private final Set<TextField> invalid = new HashSet<>();
    private EditorDocument document;
    private FileHandle source;
    private Class<?> model;
    private boolean dirty, invalidColor;
    private int roomId;
    private Runnable afterSave = () -> {};

    private Function<JsonValue, Actor> actions = value -> null;

    void actions(Function<JsonValue, Actor> provider) { actions = provider; }

    private Runnable onPreview = () -> {};
    void onPreview(Runnable action) { onPreview = action; }

    void openSubmarine(JsonValue submarine) {
        if (!canEdit() || document.scene == null) return;
        document.scene.isolated = submarine;
        document.indexChanges();
        inspect("Submarine", submarine);
        onEdit.run();
    }

    private Runnable onEdit = () -> {};

    public void onEdit(Runnable action) { onEdit = action; }
    public EditorDocument document() { return document; }
    public JsonValue selection() { return pages.isEmpty() ? null : pages.peek().node(); }

    public boolean inspect(String title, JsonValue node) {
        if (document == null || !valid()) return false;
        while (pages.size() > 1) pages.pop();
        if (selection() != node) pages.push(new Page(title, node));
        rebuild();
        return true;
    }

    public boolean canEdit() { return document != null && valid(); }

    public void edited(JsonValue value) {
        document.indexChanges();
        changed();
        inspect(value.name == null ? "Selection" : value.name, value);
    }

    // Mark a draft without rebuilding the workspace.
    void markDirty() {
        dirty=true;
        status.setText("Unsaved changes");
    }

    public void sceneChanged() { changed(); }

    public void onSaved(Runnable action) { afterSave = action; }

    public InspectorWindow(Skin skin, BitmapFont font) {
        this.skin = skin;
        labels = new Label.LabelStyle(font, Color.valueOf("D7DCE3"));
        status = label("");
        inputs.font = font;
        inputs.fontColor = Color.WHITE;
        inputs.background = skin.newDrawable("pixel", Color.valueOf("202226"));
        inputs.background.setLeftWidth(5);
        inputs.focusedBackground = skin.newDrawable("pixel", Color.valueOf("30455B"));
        inputs.focusedBackground.setLeftWidth(5);
        inputs.selection = skin.newDrawable("pixel", Color.valueOf("436A96"));
        inputs.cursor = skin.newDrawable("pixel", Color.WHITE);
        initObject();
    }

    @Override
    public void initObject() {
        setBackground(skin.newDrawable("pixel", Color.valueOf("303236")));
        var header = new Table();
        header.add(label("Inspector")).growX().minWidth(0);
        header.add(button("Revert", () -> open(source, model, roomId))).size(65, 26);
        header.add(button("Save", this::save)).size(55, 26);
        add(header).growX().pad(5).row();
        rows.top().pad(6);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        scroll.setFadeScrollBars(false);
        scroll.getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        scroll.getStyle().vScrollKnob.setMinWidth(6);
        scroll.getStyle().vScrollKnob.setMinHeight(20);
        add(scroll).grow().minSize(0).row();
        status.setEllipsis(false);
        status.setWrap(true);
        add(status).growX().pad(6).row();
    }

    public void open(FileHandle file, Class<?> type, int roomId) {
        this.roomId = roomId;
        source = file;
        model = type;
        document = null;
        dirty = false;
        invalid.clear();
        invalidColor = false;
        pages.clear();
        status.setText("");
        if (type != null) {
            try {
                document = new EditorDocument(file, type);
                var node = document.root;
                if (roomId > 0 && node.has("rooms")) {
                    for (var room : node.get("rooms")) {
                        if (room.getInt("id") == roomId) {
                            node = room;
                            break;
                        }
                    }
                }
                document.openRoom(node);
                pages.push(new Page(file.name(), node));
                enums.refresh(Gdx.files.external(SerializationPaths.ROOT + "editor/enumAvailable.json"),
                    document.identifierMetadata());
            } catch (RuntimeException | IOException error) {
                status.setText(error.getMessage());
            }
        }
        rebuild();
        onEdit.run();
    }

    public void save() {
        if (document == null || (!dirty && document.roomGrid == null) || !valid()) return;
        try {
            document.save();
            onEdit.run();
            dirty = false;
            status.setText("Saved");
            afterSave.run();
        } catch (RuntimeException | IOException error) {
            status.setText("Save failed • " + error.getMessage());
        }
    }

    public boolean canLeave() {
        if (dirty) status.setText("Save or revert changes first");
        return !dirty;
    }

    private boolean valid() {
        if (invalidColor || !invalid.isEmpty()) status.setText("Check highlighted fields");
        return !invalidColor && invalid.isEmpty();
    }

    // Keep the draft in memory. Rebuild expensive previews only when the field loses focus.
    private void refreshOnBlur(TextField input) {
        input.addListener(new com.badlogic.gdx.scenes.scene2d.utils.FocusListener() {
            private String original=input.getText();
            @Override public void keyboardFocusChanged(FocusEvent event, Actor actor, boolean focused) {
                if (focused || !dirty || original.equals(input.getText()) || !valid() || input.getStage()==null) return;
                original=input.getText();
                onEdit.run();
            }
        });
    }

    private void changed() {
        dirty = true;
        if (valid()) {
            status.setText("Unsaved changes");
            onEdit.run();
        }
    }

    private void rebuild() {
        rows.clearChildren();
        scroll.setScrollY(0);
        scroll.updateVisualScroll();
        if (pages.isEmpty()) {
            rows.add(label(source == null ? "Select a file" : "Preview unavailable")).growX();
            return;
        }
        var page = pages.peek();
        if (pages.size() > 1) {
            rows.add(button("<  Back", () -> {
                if (!valid()) return;
                if (document.scene != null && document.scene.isolated == page.node()) {
                    var placement = page.node().parent;
                    document.scene.isolated = null;
                    inspect("Transform", placement);
                    onEdit.run();
                } else { pages.pop(); rebuild(); }
            })).height(26).left();
        } else rows.add();
        String identifier = document.identifier(page.node());
        rows.add(label(identifier == null ? page.title() : identifier)).growX().minWidth(0).pad(4).row();
        var field = document.enumField(enums, page.node());
        if (field != null) {
            choices(field, page.node());
            return;
        }
        document.prepareLiquid(page.node());
        var data = page.node();
        var collection = document.collection(data);
        if (collection != null) {
            collectionRows(data, collection);
            return;
        }
        var rotation = document.submarine() == null ? null : RotationHandle.data(data);
        if (rotation != null) {
            var angle = new TextField(Float.toString(RotationHandle.degrees(data)),inputs);
            angle.setName("rotation");
            listen(angle, () -> {
                try {
                    float degrees = Float.parseFloat(angle.getText());
                    if (!Float.isFinite(degrees)) throw new NumberFormatException();
                    RotationHandle.set(data,degrees);
                    document.indexChanges();
                    invalid.remove(angle);
                    angle.setColor(Color.WHITE);
                } catch (NumberFormatException error) {
                    invalid.add(angle);
                    angle.setColor(Color.SALMON);
                }
                changed();
            });
            rows.add(label("Rotation (deg)")).width(Value.percentWidth(.40f,rows)).pad(4);
            rows.add(angle).growX().minWidth(0).height(26).pad(3).row();
        }
        var contextual = actions.apply(data);
        if (contextual != null) rows.add(contextual).colspan(2).growX().minWidth(0).pad(4).row();
        if (document.submarine() != null) {
            if (data.has("dock_radius")) {
                rows.add(label("Dock radius (px)")).pad(4);
                rows.add(control("dock_radius",data.get("dock_radius"))).growX().minWidth(0).height(26).pad(3).row();
            }
            if (data.isObject()) for (var sensor : data) {
                if (sensor.isObject() && sensor.getBoolean("is_sensor",false)) sensorSummary(sensor);
            }
            if (data.has("fixtures")) for (var sensor : data.get("fixtures"))
                if (sensor.getBoolean("is_sensor",false)) sensorSummary(sensor);
        }
        boolean fixture = data.has("is_circle") && data.has("width") && data.has("height") && data.has("radius");
        if (fixture) {
            var shapes = new Table();
            var geometry = FixtureGeometry.read(data);
            for (var kind : FixtureGeometry.Kind.values()) {
                var choice = button(kind.name(), () -> {
                    if (!valid()) return;
                    FixtureGeometry.read(data).write(data,kind);
                    changed();
                    rebuild();
                });
                choice.setChecked(geometry.kind() == kind);
                shapes.add(choice).growX().uniformX().height(26);
            }
            rows.add(shapes).colspan(2).growX().pad(4).row();
        }
        boolean rgb = RgbPicker.matches(page.node());
        boolean gradient = page.node().has("same_color_gradient_shadow");
        if (gradient || "liquid".equals(page.node().getString("__type", ""))) {
            var liquid = gradient ? page.node().parent : page.node();
            rows.add(new GradientPreview(skin, liquid)).colspan(2).growX().height(25).pad(5).row();
        }
        if (rgb && !page.node().getBoolean("same_color_gradient_shadow", false)) {
            rows.add(new RgbPicker(skin, inputs, page.node(), ok -> {
                invalidColor = !ok;
                changed();
            })).colspan(2).growX().minWidth(0).pad(6).row();
        }
        String missing = document.missingIdentifier(page.node());
        if (missing != null) {
            var input = new TextField("", inputs);
            input.setName(missing);
            refreshOnBlur(input);
            listen(input, () -> {
                var node = page.node();
                if (input.getText().isBlank()) node.remove(missing);
                else if (node.has(missing)) node.get(missing).set(input.getText());
                else node.addChild(missing, new JsonValue(input.getText()));
                markDirty();
            });
            rows.add(label(missing)).width(Value.percentWidth(.40f, rows)).pad(4);
            rows.add(input).growX().minWidth(0).height(26).pad(3).row();
        }
        if (document.scene != null && data.has("player") && data.get("player").has("scale")) {
            for (String key : java.util.List.of("width","height","scale")) {
                rows.add(label(key)).width(Value.percentWidth(.40f, rows)).pad(4);
                rows.add(control(key,data.get("player").get(key))).growX().minWidth(0).height(26).pad(3).row();
            }
        }
        var counts = new HashMap<String, Integer>();
        if (page.node().isArray()) {
            for (JsonValue item : page.node()) {
                String name = document.identifier(item);
                if (name != null) counts.merge(name, 1, Integer::sum);
            }
        }
        int index = 0;
        for (JsonValue value : page.node()) {
            String key = value.name == null ? "[" + index + "]" : value.name;
            index++;
            if (document.scene!=null && data==document.scene.room && key.equals("placements")) continue;
            if (document.scene != null && (data.has("player") || data.has("submarine"))
                && (key.startsWith("__") || key.equals("room_id") || key.equals("world_file"))) continue;
            if (rotation != null && "rotation".equals(key)) continue;
            if (document.submarine() != null && ("dock_radius".equals(key)
                || data.isObject() && value.isObject() && value.getBoolean("is_sensor",false))) continue;
            if (fixture) {
                boolean circle = FixtureGeometry.read(data).kind() == FixtureGeometry.Kind.Circle;
                if (key.equals("is_circle") || (circle && (key.equals("width") || key.equals("height")))
                    || (!circle && key.equals("radius"))) continue;
            }
            if (page.node().has("item_behavior")) {
                var type = page.node().getString("item_behavior");
                if ((key.equals("sonar") || key.equals("pulse_cost")) && !type.equals("SONAR")) continue;
                if (key.equals("grapple") && !type.equals("GRAPPLING_HOOK")) continue;
                if (key.equals("active") && type.equals("GRAPPLING_HOOK")) continue;
                if (key.equals("flashlight") && !type.equals("FLASHLIGHT")) continue;
                if (key.equals("selected") && (!document.utilityItem(page.node()) || type.equals("STORED"))) continue;
                if (key.equals("active") && !page.node().getBoolean("selected", false)) continue;
            }
            if (rgb && key.matches("red|green|blue|r|g|b")) continue;
            String itemName = page.node().isArray() ? document.identifier(value) : null;
            if (itemName != null) {
                if (counts.get(itemName) > 1) itemName = key + " " + itemName;
                var item = objectButton(itemName, key, value);
                if (RgbPicker.matches(value)) {
                    var swatch = new Image(skin.getDrawable("pixel"));
                    swatch.setColor(value.getInt("red", value.getInt("r", 0)) / 255f,
                        value.getInt("green", value.getInt("g", 0)) / 255f,
                        value.getInt("blue", value.getInt("b", 0)) / 255f, 1);
                    item.add(swatch).size(28, 16).padRight(6);
                }
                rows.add(item).colspan(2).growX().height(26).pad(3).row();
                continue;
            }
            var title = label(switch (key) {
                case "room_mode" -> "Saved mode";
                case "target_room" -> "Destination room ID";
                case "target_spawn" -> "Destination spawn ID";
                case "match_height" -> "Keep relative height";
                case "same_color_gradient_shadow" -> "Use surface RGB";
                case "mount_part_id" -> "Mounted to part";
                case "flow_kg_s" -> "Flow (kg/s)";
                case "viscosity" -> "Viscosity (water = 1)";
                case "fill_ratio" -> "Fill ratio (0-1)";
                case "gradient_shadow_scale" -> "Shadow scale (0-1)";
                default -> key.replace('_', ' ');
            });
            title.setEllipsis(false);
            title.setWrap(true);
            rows.add(title).width(Value.percentWidth(.40f, rows)).pad(4);
            rows.add(control(key, value)).growX().minWidth(0).height(26).pad(3).row();
        }
    }

    private void collectionRows(JsonValue list, EditorCollection collection) {
        for (int i = 0; i < list.size; i++) {
            int index = i;
            var item = list.get(i);
            String id = document.identifier(item);
            var row = new Table();
            row.add(objectButton(id == null ? "[" + i + "]" : id, "Item", item)).growX().minWidth(0);
            row.add(button("Up", () -> editList(() -> collection.move(list, index, -1)))).width(38);
            row.add(button("Down", () -> editList(() -> collection.move(list, index, 1)))).width(52);
            row.add(button("Copy", () -> editList(() -> collection.duplicate(item)))).width(52);
            row.add(button("X", () -> editList(() -> list.remove(index)))).width(32);
            rows.add(row).colspan(2).growX().height(28).pad(3).row();
        }
        for (String preset : collection.presets()) {
            rows.add(button("+ " + preset, () -> editList(() -> collection.add(list, preset))))
                .colspan(2).growX().height(26).pad(2).row();
        }
        rows.add(button("+ Custom", () -> editList(() -> {
            var item = collection.add(list, "custom");
            pages.push(new Page("Custom", item));
        }))).colspan(2).growX().height(26).pad(2).row();
    }

    private void editList(Runnable edit) {
        if (!valid()) return;
        edit.run();
        document.indexChanges();
        changed();
        rebuild();
    }

    private void sensorSummary(JsonValue sensor) {
        String name = "door_trigger_fix_data".equals(sensor.name) ? "Door sensor" : "Sensor";
        var size = FixtureGeometry.read(sensor);
        var summary = String.format(java.util.Locale.ROOT,"%s   %.1f x %.1f   (%.1f, %.1f)",name,
            size.width(),size.height(),sensor.getFloat("offset_x",0),sensor.getFloat("offset_y",0));
        var entry = objectButton(summary,name,sensor);
        entry.getLabel().setColor("Door sensor".equals(name) ? Color.PINK : Color.CYAN);
        rows.add(entry).colspan(2).growX().minWidth(0).height(26).pad(3).row();
    }

    private TextButton objectButton(String summary, String title, JsonValue value) {
        if (document.scene != null && "submarine".equals(value.name) && value.has("nodes"))
            return button("Edit submarine  >", () -> openSubmarine(value));
        return button(summary + "  >", () -> {
            if (!valid()) return;
            pages.push(new Page(title, value));
            rebuild();
        });
    }

    private Actor control(String key, JsonValue value) {
        if (key.equals("grid") && (value.parent == document.root || document.scene != null)) {
            var grid = document.roomGrid;
            if (grid == null) return label(value.getInt("width", 0) + " × " + value.getInt("height", 0));
            var sizes = new java.util.StringJoiner("  /  ");
            for (var layer : grid) {
                if (layer.length > 0) sizes.add(layer[0].length + " × " + layer.length);
            }
            return label(sizes.toString());
        }
        if (document.scene!=null) {
            var generators=document.scene.room.get("generators");
            var owner=value.parent;
            if (owner.parent==generators && (key.equals("style") || key.equals("tile_id"))
                || key.equals("id") && owner.parent!=null && "tiles".equals(owner.parent.name)
                || "items".equals(owner.name) && owner.parent==document.scene.room.get("layer_generation_styles"))
                return label(value.asString()+"   /   Styles");
        }
        if (key.equals("world_file") || key.equals("room_id")
            || (value.parent.has("room_mode") && (key.equals("id") || key.equals("room_mode") || key.equals("force_inactive")))) {
            return label(value.asString());
        }
        if (key.startsWith("__") || value.isNull()) {
            return label(value.isValue() && !value.isNull() ? value.asString() : "—");
        }
        var field = document.enumField(enums, value);
        if (field != null || value.isObject() || value.isArray()) {
            String summary = field == null ? (value.isArray() ? "Items" : value.getString("__type", "Object")) + " (" + value.size + ")"
                : value.isArray() ? field.domain() + " (" + value.size + ")" : value.asString();
            if (key.equals("gradient")) summary = "Bottom & shadow";
            if (key.equals("generators")) summary = "Tiles & liquids";
            return objectButton(summary, field == null ? key : field.domain(), value);
        }
        if (document.isBoolean(value)) {
            var toggle = new TextButton(value.asString(), skin);
            toggle.setName(key);
            toggle.setChecked(Boolean.parseBoolean(value.asString()));
            listen(toggle, () -> {
                if (key.equals("same_color_gradient_shadow") && !valid()) {
                    toggle.setProgrammaticChangeEvents(false);
                    toggle.setChecked(!toggle.isChecked());
                    toggle.setProgrammaticChangeEvents(true);
                    return;
                }
                if (key.equals("selected") && document.utilityItem(value.parent)) {
                    if (!valid()) { rebuild(); return; }
                    if (toggle.isChecked() && !document.selectUtility(value.parent)) {
                        status.setText("Choose a usable utility item");
                        rebuild();
                        return;
                    }
                    value.set(toggle.isChecked());
                    if (!toggle.isChecked()) value.parent.get("active").set(false);
                    changed();
                    rebuild();
                    return;
                }
                value.set(toggle.isChecked());
                toggle.setText(value.asString());
                changed();
                if (key.equals("same_color_gradient_shadow")) rebuild();
            });
            return toggle;
        }
        var input = new TextField(document.display(value), inputs);
        input.setName(key);
        boolean livePreview = document.submarine() != null && value.isNumber();
        if (!livePreview) refreshOnBlur(input);
        listen(input, () -> {
            try {
                if ((key.equals("width") || key.equals("height") || key.equals("scale"))
                    && (value.parent.has("target_room") || value.parent.has("scale"))
                    && !(Float.parseFloat(input.getText()) > 0)) throw new NumberFormatException();
                if ((key.equals("width") || key.equals("height") || key.equals("radius"))
                    && document.submarine() != null && Float.parseFloat(input.getText()) <= 0)
                    throw new NumberFormatException();
                if ((key.equals("flow_kg_s") || key.equals("viscosity")) && Float.parseFloat(input.getText()) <= 0)
                    throw new NumberFormatException();
                if (key.equals("gradient_shadow_scale") || key.equals("fill_ratio") || key.equals("fill_target")) {
                    float scale = Float.parseFloat(input.getText());
                    if (scale < 0 || scale > 1) throw new NumberFormatException();
                }
                document.edit(value, input.getText());
                input.setColor(Color.WHITE);
                invalid.remove(input);
            } catch (IllegalArgumentException error) {
                invalid.add(input);
                input.setColor(Color.SALMON);
            }
            markDirty();
            if (valid() && livePreview) onPreview.run();
        });
        return input;
    }

    private void choices(EnumCatalog.Field field, JsonValue value) {
        for (String name : field.options().keySet()) {
            var option = button(name, () -> {
                field.toggle(value, name);
                if ("item_behavior".equals(value.name)) {
                    if ("STORED".equals(name)) value.parent.get("selected").set(false);
                    value.parent.get("active").set(false);
                    document.indexChanges();
                }
                changed();
                if (field.encoding() == EnumCatalog.Encoding.SINGLE) pages.pop();
                rebuild();
            });
            option.setProgrammaticChangeEvents(false);
            option.setChecked(field.selected(value, name));
            rows.add(option).colspan(2).growX().height(26).pad(1).row();
        }
    }

    private Label label(String text) {
        var label = new Label(text, labels);
        label.setEllipsis(true);
        return label;
    }

    private TextButton button(String text, Runnable action) {
        var button = new TextButton(text, skin);
        button.setProgrammaticChangeEvents(false);
        listen(button, () -> button.setChecked(false));
        button.getLabel().setEllipsis(true);
        listen(button, action);
        return button;
    }

    private void listen(Actor actor, Runnable action) {
        actor.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor target) { action.run(); }
        });
    }

    public void setFont(BitmapFont font) {
        if (labels.font == font) return;
        labels.font = inputs.font = font;
        status.setStyle(labels);
        clearChildren();
        initObject();
        invalid.clear();
        rebuild();
    }
}

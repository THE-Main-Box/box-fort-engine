package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing.Layer;
import official.sketchbook.game.screen_related.utils.DockedWindow;
import official.sketchbook.game.screen_related.utils.VisualMove;
import official.sketchbook.game.serialization.editor.EditorDocument;
import official.sketchbook.game.serialization.editor.SubmarineEdits;
import official.sketchbook.game.serialization.editor.WallSplit;
import official.sketchbook.game.serialization.editor.SubmarineOutline;
import official.sketchbook.game.serialization.editor.SubmarineOutline.Item;

import java.util.IdentityHashMap;
import java.util.Map;

public final class SubmarineWindow extends DockedWindow {
    private final Skin skin;
    private final InspectorWindow inspector;
    private final Runnable showInspector;
    private final SubmarinePanel preview;
    private final Table rows = new Table();
    private final ScrollPane scroll = new ScrollPane(rows, new ScrollPane.ScrollPaneStyle());
    private final Map<JsonValue, Boolean> expanded = new IdentityHashMap<>();
    private final Map<JsonValue, TextButton> buttons = new IdentityHashMap<>();
    private final java.util.List<Item> visible = new java.util.ArrayList<>();
    private final Table filters = new Table();
    private TextButton heading, hierarchy;
    private final Table tools = new Table();
    private EditorPopup popup;
    private EditorDocument document;
    private SubmarineOutline outline;
    private boolean refresh, narrow;
    private Layer layerBeforeSplit;

    public boolean modal() { return popup != null && popup.getStage() != null; }
    public void closePopup() { if (modal()) popup.hide(null); }
    public void popupKey(int key) {
        if (getStage().getKeyboardFocus() instanceof TextField) {
            if (key == Keys.ENTER) getStage().setKeyboardFocus(popup);
            return;
        }
        popup.navigate(key);
    }

    public SubmarineWindow(Skin skin, InspectorWindow inspector, Runnable showInspector) {
        this.skin = skin;
        this.inspector = inspector;
        this.showInspector = showInspector;
        inspector.onPreview(() -> refresh = true);
        inspector.actions(this::inspectorActions);
        preview = new SubmarinePanel(skin.get("pixel", Texture.class), this::select, inspector);
        initObject();
    }

    @Override public void initObject() {
        setBackground(skin.newDrawable("pixel", Color.valueOf("242529")));
        var top = new Table();
        top.add(filters).growX().minWidth(0).height(28).row();
        top.add(tools).growX().minWidth(0).height(27).row();
        top.add(preview).grow().minSize(0);
        var bottom = new Table();
        heading = button("Outline", () -> select(document.submarine()));
        var header = new Table();
        hierarchy = button("Nodes", () -> select(document.submarine()));
        header.add(hierarchy).width(94).height(26);
        header.add(heading).growX().minWidth(0).height(26);
        header.add(button("Collapse", () -> {
            expanded.clear();
            if (outline != null) for (var root : outline.roots)
                if (root.source() != null) expanded.put(root.source(),false);
            rebuildRows();
        })).width(82).height(26);
        bottom.add(header).growX().minWidth(0).row();
        rows.top().pad(4);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        scroll.setFadeScrollBars(false);
        scroll.getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        scroll.getStyle().vScrollKnob.setMinWidth(6);
        scroll.getStyle().vScrollKnob.setMinHeight(20);
        bottom.add(scroll).grow().minSize(0);
        var handle = skin.newDrawable("pixel", Color.valueOf("454951"));
        handle.setMinHeight(6);
        var split = new SplitPane(top, bottom, true, new SplitPane.SplitPaneStyle(handle));
        split.setSplitAmount(.52f);
        add(split).grow().minSize(0);
        rebuildFilters();
    }

    private Actor inspectorActions(JsonValue source) {
        if (inspector.document().submarine() == null || source.parent == null) return null;
        var actions = new Table();
        actions.defaults().growX().minWidth(0).height(26).padRight(1);
        if (WallSplit.supports(source)) {
            actions.add(button("Split wall", () -> splitWall(source)));
        } else if (SubmarineEdits.isGroup(source)) {
            actions.add(button("+ Target", () -> partsMenu("target",source)));
            actions.add(button("Copy", () -> duplicate(source)));
            actions.add(button("Delete group", () -> deleteGroup(source)));
        } else if ("groups".equals(source.name) && SubmarineEdits.isController(source.parent)) {
            actions.add(button("+ Group", () -> addGroup(source.parent)));
        } else if ("exterior".equals(source.parent.name)) {
            actions.add(button("Split edge", () -> splitVertex(source)));
            if (source.parent.size > 3) actions.add(button("Remove vertex", () -> removeVertex(source)));
        } else if ("component_list".equals(source.parent.name)) {
            actions.add(button("+ Component", () -> partsMenu("components",source)));
            actions.add(button("Copy", () -> duplicate(source)));
            actions.add(button("Delete component", () -> deleteComponent(source)));
            if (SubmarineEdits.isController(source)) {
                actions.row();
                actions.add(button("+ Group", () -> addGroup(source))).colspan(3);
            } else if (SubmarinePartsWindow.isTrigger(source)) {
                actions.row();
                actions.add(button("Connect", () -> partsMenu("connect",source))).colspan(3);
            }
        } else if ("component_list".equals(source.name) || "nodes".equals(source.parent.name)) {
            actions.add(button("+ Component", () -> partsMenu("components",source)));
            if ("nodes".equals(source.parent.name))
                actions.add(button("Delete node", () -> deleteNode(source)));
        } else return null;
        return actions;
    }

    private void splitVertex(JsonValue vertex) {
        if (!busy() && inspector.canEdit()) inspector.edited(SubmarineEdits.splitEdge(vertex));
    }

    private void removeVertex(JsonValue vertex) {
        if (!busy() && inspector.canEdit() && vertex.parent.size > 3)
            inspector.edited(SubmarineEdits.removeVertex(vertex));
    }

    private void partsMenu(String mode) {
        partsMenu(mode, inspector.selection());
    }

    private void partsMenu(String mode, JsonValue context) {
        if (!inspector.canEdit() || busy()) return;
        if ("connect".equals(mode)) {
            if (!document.submarine().has("nodes")) return;
            preview.cable = new CableTool(document.submarine(),context,this::chooseInput);
            rebuildFilters();
            getStage().setKeyboardFocus(this);
            return;
        }
        var parts = new SubmarinePartsWindow(skin,document.submarine(), value -> {
            inspector.edited(value);
            if ("target".equals(mode)) {
                expanded.put(value,true);
                expanded.put(value.get("configs"),true);
                return;
            }
            if (buttons.containsKey(value)) return;
            preview.filter = null;
            preview.fit();
            rebuildFilters();
        });
        switch (mode) {
            case "components" -> parts.components(context);
            case "target" -> parts.addTarget(context);
            case "draw" -> parts.chooseNode(context, node -> {
                if (parts.getStage() != null) parts.hide(null);
                drawHull(node);
            });
            default -> parts.addMenu(inspector.selection());
        }
        if (busy()) return;
        popup = parts;
        popup.open(getStage());
    }

    private void drawHull(JsonValue node) {
        if (!inspector.canEdit() || busy()) return;
        inspector.inspect("Node", node);
        if (preview.filter != Layer.EXTERIOR) preview.filter = null;
        preview.hull.start(node);
        refresh = true;
        rebuildFilters();
        getStage().setKeyboardFocus(this);
    }

    private void chooseInput(JsonValue source, JsonValue target) {
        var parts = new SubmarinePartsWindow(skin,document.submarine(), value -> {
            cancelDrawing();
            inspector.edited(value);
        });
        parts.inputs(source,target);
        popup = parts;
        parts.open(getStage());
        parts.setHeight(Math.min(parts.getHeight(),260));
        parts.setY((getStage().getHeight()-parts.getHeight())/2);
    }

    private boolean busy() { return preview.cable != null || preview.split != null || preview.hull.drawing(); }

    private void splitWall(JsonValue wall) {
        if (busy() || !inspector.canEdit()) return;
        inspector.inspect("Wall",wall);
        layerBeforeSplit = preview.filter;
        preview.filter = Layer.WALL;
        preview.selection = wall;
        rebuildRows();
        preview.split = new WallSplit(wall);
        rebuildFilters();
        getStage().setKeyboardFocus(this);
    }

    private void applySplit() {
        if (preview.split == null || !inspector.canEdit()) return;
        var other = preview.split.apply();
        cancelDrawing();
        inspector.edited(other);
    }

    public boolean cancelDrawing() {
        if (preview.cable != null) {
            preview.cable = null;
            rebuildFilters();
            return true;
        }
        if (preview.split != null) {
            preview.split = null;
            preview.filter = layerBeforeSplit;
            refresh = true;
            rebuildFilters();
            return true;
        }
        if (!preview.hull.drawing()) return false;
        preview.hull.start(null);
        rebuildFilters();
        return true;
    }

    private void finishDrawing() {
        if (!inspector.canEdit()) return;
        var polygon = preview.hull.finish();
        if (polygon == null) return;
        inspector.edited(polygon);
        expanded.put(polygon,true);
        rebuildFilters();
    }

    public void duplicateSelection() {
        duplicate(inspector.selection());
    }

    private void duplicate(JsonValue source) {
        if (source == null || source.parent == null || busy() || !inspector.canEdit()) return;
        boolean group = SubmarineEdits.isGroup(source);
        if (!group && !"component_list".equals(source.parent.name)) return;
        var copy = SubmarineEdits.duplicate(source);
        if (group) {
            expanded.put(copy,true);
            if (copy.has("configs")) expanded.put(copy.get("configs"),true);
        } else {
            new VisualMove(copy,0,1).apply(SubmarineEdits.copyOffset(copy),0,0);
            preview.filter = null;
            rebuildFilters();
        }
        inspector.edited(copy);
    }

    private void addGroup(JsonValue controller) {
        if (busy() || !inspector.canEdit()) return;
        var group = SubmarineEdits.createGroup(controller,"command");
        expanded.put(controller,true);
        expanded.put(group.parent,true);
        inspector.edited(group);
    }

    private void deleteGroup(JsonValue group) {
        confirmDelete("group", group.getString("name",""),
            "Only this group and its target settings will be removed.",
            () -> inspector.edited(SubmarineEdits.removeGroup(group)));
    }

    private void deleteNode(JsonValue node) {
        int remaining = node.parent.size - 1;
        String message = remaining == 0 ? "Last node. Add a new node before saving."
            : "Removes its parts, components and links.";
        confirmDelete("node",node.getString("id","Node") + "    /    " + node.parent.size + " -> " + remaining,
            message, () -> {
                expanded.keySet().removeIf(item -> SubmarineEdits.ancestor(item,"nodes") == node);
                var next = SubmarineEdits.removeNode(node);
                preview.filter = null;
                preview.fit();
                inspector.edited(next);
                rebuildFilters();
            });
    }

    private void deleteComponent(JsonValue component) {
        confirmDelete("component",component.getString("id"),
            "Also removes its connections and empty commands.",
            () -> inspector.edited(SubmarineEdits.removeComponent(component)));
    }

    private void confirmDelete(String kind, String name, String message, Runnable remove) {
        if (busy() || !inspector.canEdit()) return;
        var dialog = new EditorPopup("Delete " + kind + "?", skin);
        dialog.rows.add(dialog.label(name)).row();
        dialog.rows.add(dialog.label(message)).row();
        dialog.option("Cancel", () -> dialog.hide(null));
        dialog.option("Delete " + kind, () -> {
            remove.run();
            dialog.hide(null);
        });
        popup = dialog;
        dialog.open(getStage());
    }

    @Override protected void sizeChanged() {
        super.sizeChanged();
        if (narrow != (getWidth() < 460)) {
            narrow = getWidth() < 460;
            rebuildFilters();
        }
    }

    private void rebuildFilters() {
        rows.setTouchable(busy() ? Touchable.disabled : Touchable.childrenOnly);
        tools.clearChildren();
        filters.clearChildren();
        tools.defaults().grow().minWidth(0).padRight(1);
        if (preview.cable != null) {
            tools.add(button("Cancel wire",this::cancelDrawing));
            tools.add(button("Fit",preview::fit));
            var hint = new Label("Wire    Drag from orange to cyan",
                new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.SKY));
            hint.setEllipsis(true);
            filters.add(hint).grow().minWidth(0);
            return;
        }
        if (preview.split != null) {
            var cut = preview.split;
            tools.add(button("Apply",this::applySplit));
            tools.add(button("Cancel",this::cancelDrawing));
            filters.defaults().grow().minWidth(0).padRight(1);
            filters.add(button("Cut -",() -> cut.adjust(-1,0)));
            filters.add(button("Cut +",() -> cut.adjust(1,0)));
            filters.add(button("Gap -",() -> cut.adjust(0,-1)));
            filters.add(button("Gap +",() -> cut.adjust(0,1)));
        } else if (preview.hull.drawing()) {
            tools.add(button("Finish", this::finishDrawing));
            tools.add(button("Undo point", preview.hull::undo));
            tools.add(button("Cancel", this::cancelDrawing));
        } else {
            tools.add(button("+ Add", () -> partsMenu("add")));
            if (!narrow) tools.add(button("+ Component", () -> partsMenu("components"))).prefWidth(122);
            if (preview.filter == Layer.EXTERIOR && document != null && document.submarine().has("nodes")
                && document.submarine().get("nodes").size > 0)
                tools.add(button("Draw hull", () -> partsMenu("draw")));
            else tools.add(button("Connect", () -> partsMenu("connect")));
        }
        tools.add(button("Grid " + preview.grid(), () -> {
            preview.cycleGrid();
            rebuildFilters();
        }));
        if (!busy() && preview.filter != Layer.EXTERIOR) {
            tools.add(button("Tilesets", this::tilesets));
        }
        tools.add(button("Fit",preview::fit));
        if (preview.split != null) return;
        if (preview.hull.drawing()) {
            var info = new Label("Drawing outer hull   /   Finish replaces this node's hull",
                new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.SKY));
            info.setEllipsis(true);
            info.setAlignment(Align.center);
            filters.add(info).grow().minWidth(0);
            return;
        }
        filter("All", null);
        filter("Hull", Layer.EXTERIOR);
        filter(narrow ? "Inside" : "Interior", Layer.INTERIOR);
        filter("Walls", Layer.WALL);
        filter(narrow ? "Shapes" : "Fixtures", Layer.DEVICE);
        filter("Images", Layer.IMAGE);
    }

    private void tilesets() {
        if (!inspector.canEdit()) return;
        popup = new TilesetWindow(skin,document.submarine(),inspector.selection(), value -> {
            inspector.edited(value);
            preview.filter = Layer.IMAGE;
            preview.fit();
            rebuildFilters();
        });
        popup.open(getStage());
    }

    private void filter(String title, Layer layer) {
        var button = button(title, () -> {
            preview.filter = layer;
            refresh = true;
            rebuildFilters();
        });
        button.setChecked(preview.filter == layer);
        filters.add(button).grow().minWidth(0).uniformX().padRight(1);
    }

    public void refreshFont() {
        heading.setStyle(skin.get(TextButton.TextButtonStyle.class));
        rebuildFilters();
        rebuildRows();
    }

    private JsonValue activeSubmarine;

    public boolean sync() {
        if (preview.cable != null || preview.split != null) cancelDrawing();
        var next = inspector.document();
        if (next == null || next.submarine() == null) next = null;
        var source = next == null ? null : next.submarine();
        if (document != next || activeSubmarine != source) {
            activeSubmarine = source;
            preview.hull.start(null);
            document = next;
            expanded.clear();
            scroll.setScrollY(0);
            scroll.updateVisualScroll();
            preview.fit();
            preview.filter = null;
            rebuildFilters();
            if (next == null) {
                outline = null;
                preview.build(null, java.util.List.of());
                preview.selection = null;
                rebuildRows();
            }
        }
        refresh = document != null;
        return refresh;
    }

    @Override public void update(float delta) {
        if (document == null) return;
        if (refresh) {
            refresh = false;
            outline = null;
            try {
                outline = new SubmarineOutline(document);
                rebuildRows();
                preview.build(document.submarine(), outline.palette);
            } catch (RuntimeException error) {
                preview.build(null, java.util.List.of());
                rebuildRows();
                rows.add(button("Preview unavailable: " + error.getMessage(), showInspector)).growX().minWidth(0).row();
            }
        }
        if (preview.split != null) {
            if (inspector.selection() != preview.selection) {
                cancelDrawing();
                return;
            }
            if (preview.split.consumeChanges() && outline != null) preview.build(document.submarine(),outline.palette);
            heading.setText(preview.split.hint());
            return;
        }
        var selected = inspector.selection();
        heading.setText(narrow && !busy()
            ? (official.sketchbook.game.screen_related.utils.RotationHandle.data(selected) != null ? "Pink: rotate" : "Pan: middle drag")
            : preview.heading(selected));
        if (preview.selection != selected) {
            boolean previousHull = preview.editingHull();
            var previous = preview.selection;
            preview.selection = selected;
            if (selected != null && selected.getBoolean("is_sensor",false)
                && preview.filter != null && preview.filter != Layer.DEVICE) {
                preview.filter = null;
                rebuildFilters();
            }
            if (preview.filter != Layer.DEVICE && (fixtureSelection(previous) || fixtureSelection(selected)) && outline != null)
                preview.build(document.submarine(),outline.palette);
            if (previousHull != preview.editingHull()) rebuildFilters();
            rebuildRows();
            if (selected != null && selected != document.root && selected != document.submarine()) reveal(selected);
        }
    }

    private static boolean fixtureSelection(JsonValue value) {
        if (value == null || value.parent == null) return false;
        return "component_list".equals(value.parent.name) || "fixtures".equals(value.parent.name)
            || "part_list".equals(value.parent.name) || "fixtures".equals(value.name)
            || value.name != null && value.name.endsWith("fix_data");
    }

    public void focusOutline() {
        if (inspector.selection() == document.root && !busy()) navigate(Keys.DOWN);
    }

    public boolean navigate(int key) {
        if (preview.split != null) {
            switch (key) {
                case Keys.ENTER -> applySplit();
                case Keys.LEFT -> preview.split.adjust(-1,0);
                case Keys.RIGHT -> preview.split.adjust(1,0);
                case Keys.UP -> preview.split.adjust(0,1);
                case Keys.DOWN -> preview.split.adjust(0,-1);
            }
            return true;
        }
        if (preview.hull.drawing()) {
            if (key == Keys.ENTER) finishDrawing();
            if (key == Keys.DEL || key == Keys.FORWARD_DEL) preview.hull.undo();
            return true;
        }
        if (visible.isEmpty()) return false;
        var source = inspector.selection();
        if (source != null && source.parent != null) {
            boolean vertex = "exterior".equals(source.parent.name);
            if (key == Keys.FORWARD_DEL || key == Keys.DEL) {
                if (!inspector.canEdit()) return true;
                if ("nodes".equals(source.parent.name)) deleteNode(source);
                else if (SubmarineEdits.isGroup(source)) deleteGroup(source);
                else if ("component_list".equals(source.parent.name)) deleteComponent(source);
                if (vertex) removeVertex(source);
                return true;
            }
            if (vertex && preview.editingHull() && inspector.canEdit()) {
                int dx = key == Keys.LEFT ? -1 : key == Keys.RIGHT ? 1 : 0;
                int dy = key == Keys.DOWN ? -1 : key == Keys.UP ? 1 : 0;
                if (dx != 0 || dy != 0) {
                    int step = preview.snapStep();
                    new VisualMove(source,0,1).apply(dx*Math.max(1,step),dy*Math.max(1,step),step);
                    inspector.edited(source);
                    return true;
                }
            }
        }
        int index = -1;
        for (int i=0; i<visible.size(); i++) if (visible.get(i).source() == source) index = i;
        switch (key) {
            case Keys.UP -> index--;
            case Keys.DOWN -> index++;
            case Keys.ENTER -> { if (index >= 0) select(source); return true; }
            case Keys.LEFT, Keys.RIGHT -> {
                if (index < 0) index = 0;
                else {
                    boolean right = key == Keys.RIGHT;
                    var item = visible.get(index);
                    if (!item.children().isEmpty() && isOpen(source) != right) {
                        expanded.put(source, right);
                        rebuildRows();
                        reveal(source);
                        return true;
                    }
                    if (right && !item.children().isEmpty()) index++;
                    if (!right && buttons.containsKey(source.parent)) source = source.parent;
                    if (!right) { inspector.inspect(buttons.get(source).getText().toString(), source); return true; }
                }
            }
            default -> { return false; }
        }
        var next = visible.get(Math.max(0, Math.min(index, visible.size()-1)));
        inspector.inspect(next.title(), next.source());
        return true;
    }

    private boolean isOpen(JsonValue source) {
        return expanded.getOrDefault(source, "nodes".equals(source.parent.name) || "component_list".equals(source.name));
    }

    private void select(JsonValue source) {
        if (source == null || busy() || !inspector.canEdit()) return;
        if (preview.filter != null && !preview.matchesFilter(source)) {
            preview.filter = null;
            refresh = true;
            rebuildFilters();
        }
        if (!buttons.containsKey(source)) reveal(source);
        var button = buttons.get(source);
        String title = button == null ? "Submarine" : button.getText().toString();
        inspector.inspect(title, source);
        if (button != null) button.setChecked(inspector.selection() == source);
        if (getStage().getWidth() >= 960) showInspector.run();
    }

    private void reveal(JsonValue source) {
        if (!buttons.containsKey(source)) {
            for (var parent = source.parent; parent != null; parent = parent.parent) expanded.put(parent, true);
            rebuildRows();
        }
        var entry = buttons.get(source);
        if (entry == null) return;
        scroll.invalidate();
        scroll.validate();
        rows.validate();
        var row = entry.getParent();
        scroll.scrollTo(0, row.getY(), 0, row.getHeight());
    }

    private void rebuildRows() {
        var nodes = document == null ? null : document.submarine().get("nodes");
        hierarchy.setText("Nodes (" + (nodes == null ? 0 : nodes.size) + ")");
        visible.clear();
        buttons.clear();
        rows.clearChildren();
        if (outline != null) for (var item : outline.roots) row(item, 0);
    }

    private void row(Item item, int depth) {
        var source = item.source();
        boolean open = source != null && isOpen(source);
        var line = new Table();
        if (!item.children().isEmpty()) {
            line.add(button(open ? "-" : "+", () -> {
                expanded.put(source, !open);
                rebuildRows();
            })).size(24, 23).padRight(1);
        } else line.add().width(25);
        if (item.color() != null) {
            var swatch = new Image(skin.getDrawable("pixel"));
            swatch.setColor(item.color().color());
            line.add(swatch).size(26, 17).padRight(5);
        }
        boolean node = source != null && source.parent != null && "nodes".equals(source.parent.name);
        boolean active = source != null && source == inspector.selection();
        var entry = button(item.title(), () -> select(source));
        var style = new TextButton.TextButtonStyle(entry.getStyle());
        style.up = skin.newDrawable("pixel",Color.valueOf(node ? "364957" : depth%2==0 ? "292D33" : "24282D"));
        style.checked = skin.newDrawable("pixel",Color.valueOf("285879"));
        style.checkedFontColor = Color.WHITE;
        style.fontColor = node ? Color.valueOf("C3E7FA") : !item.children().isEmpty() ? Color.valueOf("A6C6D8") : Color.LIGHT_GRAY;
        entry.setStyle(style);
        entry.getLabel().setAlignment(Align.left);
        entry.padLeft(7);
        if (source == null) {
            entry.setDisabled(true);
            entry.setColor(Color.GRAY);
        } else {
            entry.setChecked(source == inspector.selection());
            buttons.put(source, entry);
            visible.add(item);
        }
        line.add(entry).growX().minWidth(0).height(node ? 28 : 24);
        if (source != null && source.parent != null) {
            if (node) {
                if (active) line.add(button("Delete", () -> deleteNode(source))).width(74).height(23).padLeft(1);
                line.add(button("Draw hull", () -> drawHull(source))).width(98).height(23).padLeft(1);
                line.add(button("+ Component", () -> partsMenu("components",source))).width(116).height(23).padLeft(1);
            } else if ("component_list".equals(source.parent.name)) {
                if (SubmarineEdits.isController(source))
                    line.add(button("+ Group", () -> addGroup(source))).width(84).height(23).padLeft(1);
                if (SubmarinePartsWindow.isTrigger(source))
                    line.add(button("Wire", () -> partsMenu("connect",source))).width(58).height(23);
                if (active) line.add(button("Copy", () -> duplicate(source))).width(58).height(23).padLeft(1);
                if (active) line.add(button("Delete", () -> deleteComponent(source))).width(74).height(23).padLeft(1);
            } else if ("groups".equals(source.name) && SubmarineEdits.isController(source.parent)) {
                line.add(button("+ Group", () -> addGroup(source.parent))).width(84).height(23).padLeft(1);
            } else if (SubmarineEdits.isGroup(source)) {
                line.add(button("+ Target", () -> partsMenu("target",source))).width(94).height(23).padLeft(1);
                if (active) line.add(button("Copy", () -> duplicate(source))).width(58).height(23).padLeft(1);
                if (active) line.add(button("Delete", () -> deleteGroup(source))).width(74).height(23).padLeft(1);
            } else if (WallSplit.supports(source)) {
                line.add(button("Split", () -> splitWall(source))).width(72).height(23).padLeft(1);
            } else if (active && "exterior".equals(source.parent.name)) {
                line.add(button("+ Point", () -> splitVertex(source))).width(78).height(23).padLeft(1);
                if (source.parent.size > 3)
                    line.add(button("Delete", () -> removeVertex(source))).width(74).height(23).padLeft(1);
            }
        }
        rows.add(line).growX().minWidth(0).padLeft(14*depth).padTop(node ? 5 : 0).padBottom(1).row();
        if (open) for (var child : item.children()) row(child, depth+1);
    }

    private TextButton button(String title, Runnable action) {
        var button = new TextButton(title, skin);
        button.setProgrammaticChangeEvents(false);
        button.getLabelCell().minWidth(0);
        button.getLabel().setEllipsis(true);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                button.setChecked(false);
                action.run();
            }
        });
        return button;
    }
}

package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing.Layer;
import official.sketchbook.game.screen_related.utils.DockedWindow;
import official.sketchbook.game.serialization.editor.EditorDocument;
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
    private final Table filters = new Table();
    private TextButton heading;
    private EditorDocument document;
    private SubmarineOutline outline;
    private boolean refresh;

    public SubmarineWindow(Skin skin, InspectorWindow inspector, Runnable showInspector) {
        this.skin = skin;
        this.inspector = inspector;
        this.showInspector = showInspector;
        preview = new SubmarinePanel(skin.get("pixel", Texture.class), this::select);
        initObject();
    }

    @Override public void initObject() {
        setBackground(skin.newDrawable("pixel", Color.valueOf("242529")));
        var top = new Table();
        top.add(filters).growX().minWidth(0).height(28).row();
        top.add(preview).grow().minSize(0);
        var bottom = new Table();
        heading = button("Outline", () -> select(document.submarine()));
        bottom.add(heading).growX().height(26).row();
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
        split.setSplitAmount(.43f);
        add(split).grow().minSize(0);
        rebuildFilters();
    }

    private void rebuildFilters() {
        filters.clearChildren();
        filter("All", null);
        filter("Hull", Layer.EXTERIOR);
        filter("Interior", Layer.INTERIOR);
        filter("Walls", Layer.WALL);
        filter("Doors", Layer.DEVICE);
        filter("Images", Layer.IMAGE);
    }

    private void filter(String title, Layer layer) {
        var button = button(title, () -> {
            preview.filter = layer;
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

    public boolean sync() {
        var next = inspector.document();
        if (next == null || next.submarine() == null) next = null;
        if (document != next) {
            document = next;
            expanded.clear();
            scroll.setScrollY(0);
            scroll.updateVisualScroll();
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
        var selected = inspector.selection();
        heading.setText(preview.heading(selected));
        if (preview.selection != selected) {
            preview.selection = selected;
            if (selected != null && selected != document.root && selected != document.submarine()) reveal(selected);
            buttons.forEach((node, button) -> button.setChecked(node == selected));
        }
    }

    private void select(JsonValue source) {
        if (source == null) return;
        if (!buttons.containsKey(source)) reveal(source);
        var button = buttons.get(source);
        String title = button == null ? "Submarine" : button.getText().toString();
        inspector.inspect(title, source);
        if (button != null) button.setChecked(inspector.selection() == source);
        showInspector.run();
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
        buttons.clear();
        rows.clearChildren();
        if (outline != null) for (var item : outline.roots) row(item, 0);
    }

    private void row(Item item, int depth) {
        var source = item.source();
        boolean open = expanded.getOrDefault(source, depth == 0 || source != null && "component_list".equals(source.name));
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
        var entry = button(item.title(), () -> select(source));
        entry.getLabel().setAlignment(Align.left);
        entry.padLeft(7);
        if (source == null) {
            entry.setDisabled(true);
            entry.setColor(Color.GRAY);
        } else {
            entry.setChecked(source == inspector.selection());
            buttons.put(source, entry);
        }
        line.add(entry).growX().minWidth(0).height(23);
        rows.add(line).growX().minWidth(0).padLeft(14*depth).padBottom(1).row();
        if (open) for (var child : item.children()) row(child, depth+1);
    }

    private TextButton button(String title, Runnable action) {
        var button = new TextButton(title, skin);
        button.setProgrammaticChangeEvents(false);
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

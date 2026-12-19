package official.sketchbook.engine.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.*;
import java.util.function.BiFunction;

/** Estado transitório por aba. O documento mantém campos desconhecidos durante a edição. */
public final class EditorDocument {
    public final String title;
    public FileHandle source;
    public JsonValue root;
    public JsonValue selection;
    BlueprintGeometry geometry;
    final com.badlogic.gdx.math.Rectangle terrainBounds=new com.badlogic.gdx.math.Rectangle();
    final java.util.ArrayList<com.badlogic.gdx.math.Rectangle> blocks=new java.util.ArrayList<>();
    private static final int HISTORY_LIMIT = 64;
    private final java.util.ArrayDeque<String> undo = new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<String> redo = new java.util.ArrayDeque<>();
    private String saved, snapshot;
    boolean framed, dirty;
    final PolygonDraft draft = new PolygonDraft();
    boolean drawingHull;
    final OrthographicCamera camera = new OrthographicCamera();
    int grid = 4;
    boolean showGrid = true;

    EditorDocument(String title, FileHandle source, JsonValue initial, BiFunction<String,Integer,JsonValue> factory) {
        this.title = title;
        this.source = source;
        root = source == null ? initial : new JsonReader().parse(source);
        if (root == null) throw new IllegalArgumentException("Empty blueprint");
        geometry = new BlueprintGeometry(root, factory);
        selection = geometry.node == null ? root : geometry.node;
        snapshot = saved = root.toJson(JsonWriter.OutputType.json);
    }

    // Somente no fim de uma operação, nunca por frame ou por pixel arrastado.
    void commit() {
        String next = root.toJson(JsonWriter.OutputType.json);
        if (snapshot.equals(next)) return;
        if (undo.size() == HISTORY_LIMIT) undo.removeFirst();
        undo.addLast(snapshot);
        redo.clear();
        snapshot = next;
        dirty = !saved.equals(snapshot);
    }

    void markSaved() {
        saved = snapshot = root.toJson(JsonWriter.OutputType.json);
        dirty = false;
    }

    boolean restore(boolean forward) {
        var from = forward ? redo : undo;
        if (from.isEmpty()) return false;
        (forward ? undo : redo).addLast(snapshot);
        snapshot = from.removeLast();
        root = new JsonReader().parse(snapshot);
        var previous = geometry;
        geometry = new BlueprintGeometry(root, previous.factory);
        if (geometry.node != null) geometry.activate(Math.min(previous.index,geometry.nodes.size-1));
        geometry.layer = previous.layer;
        geometry.isolated = previous.isolated;
        selection = geometry.node == null ? root : geometry.node;
        dirty = !saved.equals(snapshot);
        return true;
    }
}

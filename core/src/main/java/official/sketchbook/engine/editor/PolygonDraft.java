package official.sketchbook.engine.editor;

import com.badlogic.gdx.math.Vector2;

import java.util.ArrayDeque;
import java.util.ArrayList;

/** Histórico transitório de um contorno aberto. Concluir produz uma única edição na blueprint. */
final class PolygonDraft {
    final ArrayList<Vector2> points = new ArrayList<>();
    private final ArrayDeque<float[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private float[] original;
    int selected = -1;

    void clear() {
        points.clear();
        undo.clear();
        redo.clear();
        selected = -1;
        original = null;
    }

    private float[] snapshot() {
        float[] data = new float[points.size()*2];
        for (int i=0; i<points.size(); i++) {
            data[i*2] = points.get(i).x;
            data[i*2+1] = points.get(i).y;
        }
        return data;
    }

    private void load(float[] data) {
        points.clear();
        for (int i=0; i<data.length; i+=2) points.add(new Vector2(data[i],data[i+1]));
        selected = -1;
    }

    private void record(float[] before) {
        if (undo.size() == 64) undo.removeFirst();
        undo.addLast(before);
        redo.clear();
    }

    void begin(Vector2 cursor, float radius, float x, float y) {
        original = snapshot();
        selected = -1;
        float best = radius*radius;
        for (int i=0; i<points.size(); i++) {
            Vector2 p = points.get(i);
            float distance = p.dst2(cursor);
            if (distance <= best || (p.x==x && p.y==y)) {
                best = distance;
                selected = i;
            }
        }
        if (selected < 0) {
            selected = points.size();
            points.add(new Vector2(x,y));
        }
    }

    void drag(float x, float y) {
        if (original!=null) points.get(selected).set(x,y);
    }

    void end(boolean cancelled) {
        if (original == null) return;
        if (cancelled) load(original);
        else if (!java.util.Arrays.equals(original,snapshot())) record(original);
        original = null;
    }

    void remove(boolean last) {
        if (points.isEmpty() || original!=null) return;
        record(snapshot());
        points.remove(last || selected<0 ? points.size()-1 : selected);
        selected = -1;
    }

    void nudge(float dx, float dy) {
        if (selected<0 || original!=null) return;
        record(snapshot());
        points.get(selected).add(dx,dy);
    }

    void mirror(boolean horizontal) {
        if (points.isEmpty() || original!=null) return;
        record(snapshot());
        for (var p:points) {
            if (horizontal) p.x = -p.x;
            else p.y = -p.y;
        }
    }

    void restore(boolean forward) {
        var from = forward ? redo : undo;
        if (from.isEmpty() || original!=null) return;
        (forward ? undo : redo).addLast(snapshot());
        load(from.removeLast());
    }
}

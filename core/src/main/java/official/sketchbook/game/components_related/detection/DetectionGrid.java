package official.sketchbook.game.components_related.detection;

import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.util.helper.body.BodyTagHelper;
import official.sketchbook.game.util.enumerators.ObjectType;
import java.util.Arrays;

/** Snapshot in metres, centred on the sensor's position at acquisition time. */
public final class DetectionGrid {
    public enum Contact { UNKNOWN, CLEAR, STRUCTURE, MOVABLE, ENTITY }
    public static final int RADIUS = 20, SIZE = 2 * RADIUS + 1;
    private final Contact[] cells = new Contact[SIZE * SIZE];
    private float originX, originY, scale;
    private final Contact[] scratch = new Contact[SIZE * SIZE];
    private final int[] touched = new int[cells.length];
    private float[] distances;
    private float distanceScale;
    private com.badlogic.gdx.physics.box2d.World world;

    public float originX() { return originX; }
    public float originY() { return originY; }
    public boolean mapped() { return scale > 0; }
    public float range() { return scale == 0 ? 0 : RADIUS / scale; }
    public void clear() {
        scale = 0;
        world = null;
        Arrays.fill(cells, Contact.UNKNOWN);
    }

    public void checkWorld(com.badlogic.gdx.physics.box2d.World current) {
        if (world != current) {
            clear();
            world = current;
        }
    }

    // Keep previously observed cells outside the new beam in world coordinates.
    public void centre(float x, float y, float radius) {
        if (!mapped()) {
            begin(x, y, radius);
            return;
        }
        int dx = column(x) - RADIUS, dy = row(y) - RADIUS;
        if (dx == 0 && dy == 0 && Math.abs(radius - range()) < .0001f) return;
        float newScale = RADIUS / radius;
        float nextX = originX + dx / scale, nextY = originY + dy / scale;
        for (int j = 0; j < SIZE; j++) for (int i = 0; i < SIZE; i++) {
            int fromX = column(nextX + (i - RADIUS) / newScale);
            int fromY = row(nextY + (j - RADIUS) / newScale);
            scratch[j * SIZE + i] = inside(fromX, fromY) ? cell(fromX, fromY) : Contact.UNKNOWN;
        }
        System.arraycopy(scratch, 0, cells, 0, cells.length);
        Arrays.fill(scratch, null);
        originX = nextX;
        originY = nextY;
        scale = newScale;
    }

    private static boolean inside(int i, int j) { return i >= 0 && i < SIZE && j >= 0 && j < SIZE; }

    // Distances depend only on resolution and range, even when the emitter moves.
    private float[] distances() {
        if (distances == null) distances = new float[cells.length];
        if (distanceScale != scale) {
            distanceScale = scale;
            for (int j = 0; j < SIZE; j++) for (int i = 0; i < SIZE; i++) {
                float dx = (i - RADIUS) / scale, dy = (j - RADIUS) / scale;
                distances[j * SIZE + i] = Math.min(range(), (float) Math.sqrt(dx * dx + dy * dy));
            }
        }
        return distances;
    }

    public void reveal(DetectionGrid scan, float previousRadius, float radius) {
        boolean full = previousRadius < 0 && radius >= scan.range();
        float[] distance = full ? null : scan.distances();
        int count = 0;
        for (int i = 0; i < scan.cells.length; i++) {
            if (!full && (distance[i] <= previousRadius || distance[i] > radius)) continue;
            Contact contact = scan.cells[i];
            if (contact == Contact.UNKNOWN) continue;
            int x = column(scan.originX + (i % SIZE - RADIUS) / scan.scale);
            int y = row(scan.originY + (i / SIZE - RADIUS) / scan.scale);
            if (!inside(x, y)) continue;
            int index = y * SIZE + x;
            if (scratch[index] == null) {
                touched[count++] = index;
                scratch[index] = contact;
            } else if (contact.ordinal() > scratch[index].ordinal()) scratch[index] = contact;
        }
        // Resolve priority only among observations made during this reveal.
        for (int i = 0; i < count; i++) {
            int index = touched[i];
            cells[index] = scratch[index];
            scratch[index] = null;
        }
    }

    public DetectionGrid() { Arrays.fill(cells, Contact.UNKNOWN); }

    public void begin(float x, float y, float range) {
        originX = x;
        originY = y;
        scale = RADIUS / range;
        Arrays.fill(cells, Contact.UNKNOWN);
    }

    public Contact cell(int x, int y) { return cells[y * SIZE + x]; }
    public int column(float x) { return RADIUS + Math.round((x - originX) * scale); }
    public int row(float y) { return RADIUS + Math.round((y - originY) * scale); }

    public static Contact classify(Fixture fixture) {
        var tag = BodyTagHelper.resolveTag(fixture);
        var body = BodyTagHelper.getFromBodyTag(fixture);
        if ((tag != null && tag.type == ObjectType.ENTITY) || (body != null && body.type == ObjectType.ENTITY))
            return Contact.ENTITY;
        return fixture.getBody().getType() == BodyDef.BodyType.StaticBody ? Contact.STRUCTURE : Contact.MOVABLE;
    }

    public void trace(float x, float y, Contact contact) {
        int dx = column(x) - RADIUS, dy = row(y) - RADIUS;
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        for (int i = 0; i < steps; i++)
            mark(Math.round((float) dx * i / steps), Math.round((float) dy * i / steps), Contact.CLEAR);
        mark(dx, dy, contact);
    }

    private void mark(int dx, int dy, Contact contact) {
        if (Math.abs(dx) > RADIUS || Math.abs(dy) > RADIUS) return;
        int index = (dy + RADIUS) * SIZE + dx + RADIUS;
        if (contact.ordinal() > cells[index].ordinal()) cells[index] = contact;
    }
}

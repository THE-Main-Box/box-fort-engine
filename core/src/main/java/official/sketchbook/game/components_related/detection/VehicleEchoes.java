package official.sketchbook.game.components_related.detection;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.JointDef;
import com.badlogic.gdx.physics.box2d.PolygonShape;
import com.badlogic.gdx.utils.Array;
import official.sketchbook.game.gameObject_related.vehicle.Vehicle;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;

import java.util.ArrayList;
import java.util.HashSet;

import static official.sketchbook.PhysicsConfiguration.toMeters;

/** World-space hull outlines frozen at pulse time. Never retain physics bodies between pulses. */
public final class VehicleEchoes {
    private final ArrayList<VehicleSection> sections = new ArrayList<>();
    private final HashSet<VehicleSection> observations = new HashSet<>();
    private final HashSet<VehicleSection> seen = new HashSet<>();
    private final HashSet<Vehicle> vehicles = new HashSet<>();
    private final Array<Segment> lines = new Array<>();
    private int count;
    private final HashSet<Body> connectedHulls = new HashSet<>();
    java.util.Set<Body> connectedHulls() { return connectedHulls; }

    public static final class Segment {
        public float x, y, length, angle, distance;
    }
    private final Vector2 local = new Vector2();
    private float x, y, extent;

    public void begin(Body emitter, float originX, float originY) {
        count = 0;
        x = originX;
        y = originY;
        extent = 0;
        // A Box2D ray starting inside the outer hull cannot hit that hull.
        emitter.getWorld().QueryAABB(fixture -> {
            if (!fixture.isSensor() && fixture.testPoint(x, y)) include(fixture.getBody());
            return true;
        }, x - .001f, y - .001f, x + .001f, y + .001f);
        // Only outer hulls connected to the emitter are transparent. Interior walls still block.
        expand(0);
        for (var section : sections) connectedHulls.add(section.getBody());
    }

    public void observe(Body body) {
        if (body.getUserData() instanceof GameObjectTag tag && tag.owner instanceof VehicleSection section)
            observations.add(section);
    }

    private void include(Body body) {
        if (body.getUserData() instanceof GameObjectTag tag && tag.owner instanceof VehicleSection section)
            add(section);
    }

    private void add(VehicleSection section) {
        if (seen.add(section)) sections.add(section);
    }

    private void expand(int start) {
        for (int i = start; i < sections.size(); i++) {
            var section = sections.get(i);
            var body = section.getBody();
            if (body == null || !body.isActive()) continue;
            var vehicle = section.getVehicle();
            if (vehicle != null && vehicles.add(vehicle)) for (var sibling : vehicle.getSections()) add(sibling);
            for (var edge : body.getJointList())
                if (edge.joint.getType() == JointDef.JointType.WeldJoint) include(edge.other);
        }
    }

    // A pulse can originate in the gap between two docked sections, outside both
    // hull polygons. Resolve that assembly on the first hit, before clipping the ray.
    public boolean crossesConnection(Body hit) {
        if (!(hit.getUserData() instanceof GameObjectTag tag)
            || !(tag.owner instanceof VehicleSection section) || section.getBody() != hit
            || seen.contains(section)) return false;
        int start = sections.size();
        add(section);
        expand(start);
        if (sections.size() - start < 2) return false;
        // Keep the outside face opaque when approaching the vehicle from open water.
        boolean between = false;
        var a = hit.getWorldCenter();
        for (int i = start + 1; i < sections.size(); i++) {
            var other = sections.get(i).getBody();
            if (other == null || !other.isActive()) continue;
            var b = other.getWorldCenter();
            if ((a.x - x) * (b.x - x) + (a.y - y) * (b.y - y) < 0) {
                between = true;
                break;
            }
        }
        if (!between) return false;
        for (int i = start; i < sections.size(); i++) connectedHulls.add(sections.get(i).getBody());
        return true;
    }

    public void finish() {
        int start = sections.size();
        for (var section : observations) add(section);
        observations.clear();
        expand(start);
        for (var section : sections) {
            var body = section.getBody();
            if (body == null || !body.isActive()) continue;
            if (section instanceof SubmarineNode node && node.exterior.size() >= 3) {
                outline(body, node, null);
            } else {
                for (Fixture fixture : body.getFixtureList())
                    if (!fixture.isSensor() && fixture.getShape() instanceof PolygonShape polygon)
                        outline(body, null, polygon);
            }
        }
        connectedHulls.clear();
        sections.clear();
        seen.clear();
        vehicles.clear();
    }

    private void outline(Body body, SubmarineNode node, PolygonShape polygon) {
        int count = node != null ? node.exterior.size() : polygon.getVertexCount();
        float lastX = 0, lastY = 0;
        for (int i = count - 1; i >= -1; i--) {
            int index = i < 0 ? count - 1 : i;
            if (node != null) {
                var vertex = node.exterior.get(index);
                local.set(toMeters(vertex.x), toMeters(vertex.y));
            } else polygon.getVertex(index, local);
            var point = body.getWorldPoint(local);
            float dx = point.x - x, dy = point.y - y;
            extent = Math.max(extent, Math.max(Math.abs(dx), Math.abs(dy)));
            if (i < count - 1) segment(lastX, lastY, dx, dy);
            lastX = dx;
            lastY = dy;
        }
    }

    private void segment(float x1, float y1, float x2, float y2) {
        if (lines.size == count) lines.add(new Segment());
        Segment line = lines.get(count++);
        line.x = x1;
        line.y = y1;
        float dx = x2 - x1, dy = y2 - y1;
        line.length = Vector2.len(dx, dy);
        line.angle = MathUtils.atan2Deg(dy, dx);
        float t = line.length == 0 ? 0 : MathUtils.clamp(-(x1 * dx + y1 * dy) / (dx * dx + dy * dy), 0, 1);
        line.distance = Vector2.len(x1 + t * dx, y1 + t * dy);
    }

    public float extent() { return extent; }
    public int lineCount() { return count; }
    public Segment line(int index) { return lines.get(index); }
}

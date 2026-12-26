package official.sketchbook.game;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.physics.box2d.joints.WeldJointDef;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.components_related.detection.SensorScan;
import official.sketchbook.game.components_related.detection.VehicleEchoes;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.Vehicle;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.game.world_gen.serialization.inventory.SonarProfile;
import java.util.List;

final class VehicleEchoCheck {
    static SubmarineNode node(World world, float x, Vehicle vehicle) {
        BodyDef def = new BodyDef();
        def.type = BodyDef.BodyType.DynamicBody;
        def.position.set(x, 0);
        Body hull = world.createBody(def);
        PolygonShape shape = new PolygonShape();
        shape.setAsBox(1, .5f);
        hull.createFixture(shape, 1);
        shape.dispose();
        var node = new SubmarineNode(world, List.of(), 0, 0, 0, 0, false, false) {
            @Override public Body getBody() { return hull; }
            @Override public Vehicle getVehicle() { return vehicle; }
        };
        hull.setUserData(new GameObjectTag(ObjectType.VEHICLE, node));
        return node;
    }

    static void run() {
        World world = new World(new Vector2(), true);
        try {
            var emitter = world.createBody(new BodyDef());
            var sections = new java.util.ArrayList<SubmarineNode>();
            Vehicle vehicle = () -> sections;
            sections.add(node(world, 2, vehicle));
            sections.add(node(world, 6, vehicle));
            var remote = node(world, 8, null);
            var weld = new WeldJointDef();
            weld.initialize(sections.get(1).getBody(), remote.getBody(), new Vector2(7, 0));
            var joint = world.createJoint(weld);
            var scan = new SensorScan();
            var echoes = new VehicleEchoes();
            var profile = new SonarProfile();
            scan.capture(emitter, false, profile, echoes);
            assert echoes.lineCount() == 12 && echoes.extent() == 9;
            assert Math.abs(scan.vertices[242] - 1) < .001f;
            var light = new official.sketchbook.game.world_gen.serialization.inventory.FlashlightProfile();
            light.arc = 90;
            scan.capture(emitter, false, light, null);
            assert Math.abs(scan.vertices[62] - 2) < .001f;
            assert scan.samples.cell(30, 20) == official.sketchbook.game.components_related.detection.DetectionGrid.Contact.MOVABLE;
            emitter.setTransform(2, 0, 0);
            profile.range = 8;
            scan.capture(emitter, false, profile, echoes);
            assert scan.vertices[242] > 9.9f;
            // Start between sections, with a real wall beyond the hull boundary.
            emitter.setTransform(4, 0, 0);
            var wall = world.createBody(new BodyDef());
            var shape = new PolygonShape();
            shape.setAsBox(.05f, .5f);
            var door = wall.createFixture(shape, 0);
            shape.dispose();
            wall.setTransform(6, 0, 0);
            scan.capture(emitter, false, profile, echoes);
            assert Math.abs(scan.vertices[242] - 5.95f) < .001f;
            var switcher = new official.sketchbook.engine.components.objects.TangibleSwitchComponent(
                door.getFilterData().maskBits, true, List.of(door));
            switcher.setTangible(false);
            switcher.updateTangibleState();
            scan.capture(emitter, false, profile, echoes);
            assert scan.vertices[242] > 11.9f;
            switcher.setTangible(true);
            switcher.updateTangibleState();
            scan.capture(emitter, false, profile, echoes);
            assert Math.abs(scan.vertices[242] - 5.95f) < .001f;
            world.destroyBody(wall);
            emitter.setTransform(0, 0, 0);
            profile.range = 4;
            world.destroyJoint(joint);
            assert echoes.lineCount() == 12;
            scan.capture(emitter, false, profile, echoes);
            assert echoes.lineCount() == 8 && echoes.extent() == 7;
            emitter.setTransform(2, 0, 0);
            sections.get(1).getBody().setTransform(6, 0, (float) Math.PI / 2);
            profile.range = .25f;
            scan.capture(emitter, false, profile, echoes);
            assert echoes.lineCount() == 8 && Math.abs(echoes.extent() - 4.5f) < .001f;
            emitter.setTransform(2, 0, (float) Math.PI / 2);
            profile.originX = .1f;
            profile.originY = .05f;
            scan.capture(emitter, true, profile, echoes);
            assert Math.abs(scan.vertices[0] - 1.95f) < .001f;
            assert Math.abs(scan.vertices[1] + .1f) < .001f;
        } finally {
            RayCastPool.getInstance(world).dispose();
            world.dispose();
        }
    }
}

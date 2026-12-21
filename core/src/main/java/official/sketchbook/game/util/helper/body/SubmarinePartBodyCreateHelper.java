package official.sketchbook.game.util.helper.body;

import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.world_gen.blueprint.FixtureGeometry;
import static official.sketchbook.engine.world_gen.blueprint.embedded.InteriorBlueprint.DEFAULT_INSET;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.object.GameObjectTag;

import java.util.List;

import static official.sketchbook.PhysicsConfiguration.*;
import static official.sketchbook.game.util.enumerators.CollisionLayers.*;


public class SubmarinePartBodyCreateHelper {

    /// Criamos o corpo externo, o que irá interagir com o mundo físico
    public static Body createExternalBody(
        SubmarineNode node,
        List<SubmarinePart> parts,
        Transform transform,
        World world
    ) {

        //Criamos a body
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.DynamicBody;
        bodyDef.position.set(
            transform.pos.x / PPM,
            transform.pos.y / PPM
        );

        Body external = world.createBody(bodyDef);

        FixtureDef def = new FixtureDef();
        def.filter.categoryBits = (short)(VEHICLE.bit() | LIQUID_SUBMERGEABLE.bit());
        def.filter.maskBits = (short)(VEHICLE.bit() | ENVIRONMENT.bit() | PROJECTILES.bit() | LIQUID.bit());
        if (!node.exterior.isEmpty()) {
            PolygonShape shape = new PolygonShape();
            try {
                def.shape = shape;
                for (float[] polygon : HullFixtures.polygons(node.exterior)) {
                    shape.set(polygon);
                    external.createFixture(def).setUserData(new GameObjectTag(ObjectType.VEHICLE,node));
                }
            } finally {
                shape.dispose();
            }
        } else {
            // Compatibilidade com blueprints anteriores ao desenho do casco.
            for (SubmarinePart part : parts) {
                if (!part.isBoundsCalculated()) continue;
                var rect = localBounds(part);
                var center = position(part,rect.x+rect.width/2,rect.y+rect.height/2);
                def.shape = BodyCreatorHelper.createBoxShape(rect.width,rect.height,center.x,center.y,part.rotation);
                external.createFixture(def).setUserData(new GameObjectTag(ObjectType.VEHICLE,part));
                def.shape.dispose();
            }
        }

        //Setamos os dados do corpo com os dados do node, o objeto a quem esta body pertence
        external.setUserData(
            new GameObjectTag(
                ObjectType.VEHICLE,
                node
            )
        );

        return external;

    }

    /// Criamos as bodies internas
    public static Body createInternalBody(
        SubmarineNode node,
        List<SubmarinePart> parts,
        Transform transformC,
        World world
    ) {
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.KinematicBody;

        bodyDef.position.set(
            toMeters(
                transformC.pos.x
            ),
            toMeters(
                transformC.pos.y
            )
        );

        Body internal = world.createBody(bodyDef);

        for (int i = 0; i < parts.size(); i++) {
            SubmarinePart part = parts.get(i);

            for (int j = 0; j < part.fixtureDataList.size(); j++) {
                FixtureData data = part.fixtureDataList.get(j);

                List<Fixture> fixtures = BodyCreatorHelper.createFixturesFromData(data, internal, part.rotation);

                for (int k = 0; k < fixtures.size(); k++) {
                    Fixture fix = fixtures.get(k);
                    fix.setUserData(new GameObjectTag(ObjectType.VEHICLE, part));
                    part.internalFixtureList.add(fix);
                }
            }

            part.updateBounds();

            if (!part.isBoundsCalculated()) continue;

            createInternalAreaSensor(internal, part);
        }

        internal.setUserData(
            new GameObjectTag(ObjectType.VEHICLE, node)
        );

        return internal;
    }

    private static Rectangle localBounds(SubmarinePart part) {
        var bounds = new Rectangle();
        boolean first = true;
        for (var f : part.fixtureDataList) {
            if (f.isSensor()) continue;
            var rect = FixtureGeometry.read(f).bounds(f.offsetX,f.offsetY,f.rotation);
            if (first) bounds.set(rect);
            else bounds.merge(rect);
            first = false;
        }
        return bounds;
    }

    private static Vector2 position(SubmarinePart part, float x, float y) {
        var origin = part.fixtureDataList.get(0);
        return new Vector2(x,y).rotateDeg(part.rotation).add(origin.globalOffsetX,origin.globalOffsetY);
    }

    public static void createInternalAreaSensor(Body body, SubmarinePart part) {
        if (!part.interiors.isEmpty()) {
            for (var room : part.interiors)
                addSensor(body,part,room.width,room.height,room.x,room.y,room.rotation);
            return;
        }
        var rect = localBounds(part);
        float left = DEFAULT_INSET + part.getInternalMarginLeft();
        float bottom = DEFAULT_INSET + part.getInternalMarginDown();
        float width = rect.width - left - DEFAULT_INSET - part.getInternalMarginRight();
        float height = rect.height - bottom - DEFAULT_INSET - part.getInternalMarginUp();
        addSensor(body,part,width,height,rect.x+left+width/2,rect.y+bottom+height/2,0);
    }

    private static void addSensor(Body body, SubmarinePart part, float width, float height,
                                  float x, float y, float degrees) {
        if (width <= 0 || height <= 0) return;
        var center = position(part,x,y);
        Shape shape = BodyCreatorHelper.createBoxShape(width,height,center.x,center.y,part.rotation+degrees);

        FixtureDef def = new FixtureDef();
        def.shape = shape;
        def.isSensor = true;
        def.filter.categoryBits = VEHICLE.bit();
        def.filter.maskBits = VEHICLE_PASSENGER.bit();

        Fixture sensor = body.createFixture(def);

        sensor.setUserData(
            new GameObjectTag(ObjectType.DYNAMIC_INTERNAL_AREA, part)
        );

        shape.dispose();
    }
}

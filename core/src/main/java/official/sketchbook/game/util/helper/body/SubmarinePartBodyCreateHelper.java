package official.sketchbook.game.util.helper.body;

import com.badlogic.gdx.physics.box2d.*;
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

        //Para cada parte existente
        for (int i = 0; i < parts.size(); i++) {
            SubmarinePart part = parts.get(i);
            if (!part.isBoundsCalculated()) continue;

            //A partir das dimensões internas definimos os dados da composição da body
            float width = part.getWidth();            //Largura
            float height = part.getHeight();           //Altura
            float centerX = part.getCenterX();   //Centro no eixo x
            float centerY = part.getCenterY();   //Centro no eixo y

            //Criamos o shape do corpo, sempre o mais simples possível
            Shape externalShape = BodyCreatorHelper.createBoxShape(
                toPixels(width),
                toPixels(height),
                toPixels(centerX),
                toPixels(centerY)
            );

            //Determinamo algumas coisas importantes para o bom funcionamento da body externa
            FixtureDef externalDef = new FixtureDef();      //Determinamos sua existencia
            externalDef.shape = externalShape;              //Aplicamos seu formato

            /*Como é um corpo que irá interagir com o mundo físico,
             * não pode ser um sensor*/
            externalDef.isSensor = false;

            //O que este é
            externalDef.filter.categoryBits = (short) (
                VEHICLE.bit()
                    |
                    LIQUID_SUBMERGEABLE.bit()
            );

            //Com o que pode interagir
            externalDef.filter.maskBits = (short) (
                VEHICLE.bit()
                    |
                    ENVIRONMENT.bit()
                    |
                    PROJECTILES.bit()
                    |
                    LIQUID.bit()
            );

            //Adicionamos ao rastreamento de fixture externa a fixture que acabamos de criar
            Fixture externalFix = external.createFixture(externalDef);

            externalFix.setUserData(
                new GameObjectTag(
                    ObjectType.VEHICLE,
                    part
                )
            );

            //Liberamos o uso da shape
            externalShape.dispose();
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

                List<Fixture> fixtures = BodyCreatorHelper.createFixturesFromData(data, internal);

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

    /// Criamos o sensor que determina qual é a area interna do sub
    public static void createInternalAreaSensor(Body body, SubmarinePart part) {

        float toInteriorMargin = 2f;

        // fallback seguro: usa bounds já calculado (independente do formato original)
        float marginLeft = (toInteriorMargin + part.getInternalMarginLeft()) / PPM;
        float marginRight = (toInteriorMargin + part.getInternalMarginRight()) / PPM;
        float marginUp = (toInteriorMargin + part.getInternalMarginUp()) / PPM;
        float marginDown = (toInteriorMargin + part.getInternalMarginDown()) / PPM;

        float minX = part.getInternalMinX() + marginLeft;
        float maxX = part.getInternalMaxX() - marginRight;
        float minY = part.getInternalMinY() + marginDown;
        float maxY = part.getInternalMaxY() - marginUp;

        float width = maxX - minX;
        float height = maxY - minY;
        float centerX = (minX + maxX) / 2f;
        float centerY = (minY + maxY) / 2f;

        Shape shape = BodyCreatorHelper.createBoxShape(
            width * PPM,
            height * PPM,
            centerX * PPM,
            centerY * PPM
        );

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

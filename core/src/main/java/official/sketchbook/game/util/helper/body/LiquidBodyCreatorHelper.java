package official.sketchbook.game.util.helper.body;

import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.FixtureDef;
import com.badlogic.gdx.physics.box2d.PolygonShape;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.game.gameObject_related.liquid.model.Liquid;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;
import official.sketchbook.game.util.enumerators.CollisionLayers;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.object.GameObjectTag;

import static official.sketchbook.engine.util.helper.physics.CollisionBitImplantation.apply;

public class LiquidBodyCreatorHelper {

    public static Fixture createLiquidFixture(LiquidRegion region, Body body, Liquid liquid) {
        //Seta a posição da body no centro da criação de mundo,
        // para que a posição relativa das fixtures seja relativa a geração de mundo
        body.setTransform(0, 0, 0);

        // Usa BodyCreatorHelper para criar a shape
        PolygonShape shape = BodyCreatorHelper.createBoxShape(
            region.getWidth(),
            region.getHeight(),
            region.getX(),
            region.getY()
        );

        // Cria FixtureDef como sensor
        FixtureDef fixtureDef = new FixtureDef();
        fixtureDef.shape = shape;
        fixtureDef.isSensor = true;     //Não iremos usar essa body para física, então teremos ela como sensor
        fixtureDef.density = 0;         //Não iremos usar densidade
        fixtureDef.friction = 0;        //Não iremos usar fricção
        fixtureDef.restitution = 0;     //Muito menos restituição

        // Aplica bits de colisão
        apply(
            fixtureDef,
            CollisionLayers.LIQUID.bit(),               // Category
            CollisionLayers.LIQUID_SUBMERGEABLE.bit()   //mask
        );

        //Criamos a fixture em si
        Fixture toReturn = body.createFixture(fixtureDef);

        // Aplicamos a userData na fixture para que possamos detectar os dados
        body.setUserData(
            new GameObjectTag(
                ObjectType.LIQUID,
                liquid
            )
        );

        //Liberamos o shape
        shape.dispose();

        return toReturn;
    }
}

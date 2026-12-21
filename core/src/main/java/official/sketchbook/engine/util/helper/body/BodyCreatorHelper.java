package official.sketchbook.engine.util.helper.body;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.PhysicsConfiguration.toMeters;


public class BodyCreatorHelper {

    public static Body createVoidBody(World world, float x, float y, BodyDef.BodyType bodyType){
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.KinematicBody;
        bodyDef.position.set(x, y);

        return world.createBody(bodyDef);
    }

    /**
     * Factory que cria e anexa fixtures na body a partir de um FixtureData.
     * Sempre retorna a lista de fixtures criadas, seja 1 (círculo/retângulo) ou N (cápsula).
     * Retorna lista vazia se o FixtureData for inválido.
     */
    public static List<Fixture> createFixturesFromData(FixtureData data, Body target) {
        List<Fixture> created = new ArrayList<>();

        if (data.isCapsule() && data.width != data.height) {
            int before = target.getFixtureList().size;

            createCapsuleFixture(
                target,
                data.width,
                data.height,
                data.offsetX + data.globalOffsetX,
                data.offsetY + data.globalOffsetY,
                data.density,
                data.friction,
                data.restitution,
                data.categoryBit,
                data.maskBit
            );

            for (int k = before; k < target.getFixtureList().size; k++) {
                Fixture fix = target.getFixtureList().get(k);
                fix.setSensor(data.isSensor());
                created.add(fix);
            }

            return created;
        }

        Shape shape = null;

        if (data.isCircle() || data.isCapsule()) {
            shape = createCircleShape(
                data.isCapsule() ? data.width/2 : data.radius,
                data.offsetX + data.globalOffsetX,
                data.offsetY + data.globalOffsetY
            );
        } else if (data.isRectangle()) {
            shape = createBoxShape(
                data.width,
                data.height,
                data.offsetX + data.globalOffsetX,
                data.offsetY + data.globalOffsetY
            );
        }

        if (shape == null) return created;

        FixtureDef def = createFixture(
            shape,
            data.density,
            data.friction,
            data.restitution,
            data.categoryBit,
            data.maskBit
        );

        def.isSensor = data.isSensor();

        created.add(target.createFixture(def));

        shape.dispose();

        return created;
    }

    /**
     * Criação de uma body Quadrangular
     *
     * @param world       mundo físico a ser instanciado
     * @param width       largura do corpo
     * @param height      altura do corpo
     * @param type        tipo do corpo a ser criado
     * @param restitution restituição de movimento ao colidir
     * @param density     densidade do corpo
     * @param friction    fricção do corpo com outros corpos
     * @param position    posição do corpo
     */
    public static Body createBox(
        World world,
        Vector2 position,
        float rotation,
        float width,
        float height,
        BodyDef.BodyType type,
        float density,
        float friction,
        float restitution,
        short category,
        short mask
    ) {
        if (world == null) return null;

        BodyDef bodyDef = new BodyDef();
        bodyDef.type = type;
        bodyDef.position.set(                   //Define posição no mundo
            toMeters(position.x),
            toMeters(position.y)
        );

        bodyDef.angle = rotation * MathUtils.degreesToRadians;

        Body body = world.createBody(           //Instancia uma body
            bodyDef
        );

        PolygonShape shape = createBoxShape(    //Cria um formato em caixa pra body
            width,
            height,
            0,
            0
        );

        body.createFixture(                     //Cria as propriedades da body
            createFixture(                      //Define essas propriedades
                shape,
                density,
                friction,
                restitution,
                category,
                mask
            )
        );

        shape.dispose();


        return body;
    }

    /**
     * Criamos um body com uma fixture circular
     *
     * @param world       mundo físico de onde a body será instanciada
     * @param position    posição na qual a body estará presente (será convertida para metros automaticamente)
     * @param radius      raio da body
     * @param type        tipo do corpo a ser criado
     * @param density     densidade do corpo em questão
     * @param friction    fricção do corpo com o mundo ao redor
     * @param restitution o quanto que a body poderá saltar após uma colisão, uma restituição de movimento
     */
    public static Body createCircle(
        World world,
        Vector2 position,
        float radius,
        BodyDef.BodyType type,
        float density,
        float friction,
        float restitution,
        short category,
        short mask
    ) {
        if (world == null) return null;

        BodyDef bodyDef = new BodyDef();        //Criamos os valores padrão para o corpo
        bodyDef.type = type;                    //Definimos o tipo do corpo
        bodyDef.position.set(                   //Definimos a posição dentro do world
            toMeters(position.x),
            toMeters(position.y)
        );

        Body body = world.createBody(
            bodyDef                             //Criamos a body
        );

        CircleShape shape = createCircleShape(  //Criamos o formato do corpo
            radius,
            0,
            0
        );

        body.createFixture(                     //Definimos as propriedades da body
            createFixture(                      //Definimos uma propriedade de circulo
                shape,
                density,
                friction,
                restitution,
                category,
                mask
            )
        );

        shape.dispose();

        return body;
    }

    /**
     * Criamos uma shape de círculo
     *
     * @param radius raio do circulo
     * @param rX     posição relativa à body no eixo X
     * @param rY     posição relativa à body no eixo Y
     */
    public static CircleShape createCircleShape(float radius, float rX, float rY) {
        CircleShape shape = new CircleShape();  //Inicia um formato em circulo

        shape.setRadius(                        //Define o raio
            toMeters(radius)
        );
        shape.setPosition(                      //Define a posição da forma
            new Vector2(
                toMeters(rX),
                toMeters(rY)
            )
        );

        return shape;
    }

    /**
     * Cria um corpo em forma de cápsula (capsule body), que pode ser vertical ou horizontal
     * dependendo da relação entre largura e altura fornecida.
     * <p>
     * A cápsula é formada por dois círculos e dois segmentos de borda conectando-os.
     * - Se largura > altura: a cápsula é horizontal (círculos laterais)
     * - Se altura >= largura: a cápsula é vertical (círculos superior/inferior)
     *
     * @param world       Mundo físico Box2D
     * @param position    Posição central do corpo em pixels
     * @param width       Largura total do corpo em pixels
     * @param height      Altura total do corpo em pixels
     * @param type        Tipo de corpo (estático, dinâmico, cinemático)
     * @param density     Densidade física da fixture
     * @param friction    Fricção da fixture
     * @param restitution Restituição (elasticidade) da fixture
     * @return Um corpo cápsula configurado e pronto para uso
     */
    public static Body createCapsuleBody(
        World world,
        Vector2 position,
        float rotation,
        float width,
        float height,
        BodyDef.BodyType type,
        float density,
        float friction,
        float restitution,
        short category,
        short mask
    ) {
        if (world == null) return null;

        BodyDef bodyDef = new BodyDef();
        bodyDef.type = type;
        bodyDef.position.set(
            toMeters(position.x),
            toMeters(position.y)
        );
        bodyDef.angle = rotation * MathUtils.degreesToRadians;

        Body body = world.createBody(bodyDef);

        createCapsuleFixture(
            body,
            width,
            height,
            0,
            0,
            density,
            friction,
            restitution,
            category,
            mask
        );

        return body;
    }

    public static void createCapsuleFixture(
        Body body,
        float width,
        float height,
        float offsetX,
        float offsetY,
        float density,
        float friction,
        float restitution,
        short category,
        short mask
    ) {
        boolean isHorizontal = width > height;

        float radius = isHorizontal ? height / 2f : width / 2f;
        float halfLength = isHorizontal ? width / 2f : height / 2f;

        // offsets em metros
        float ox = toMeters(offsetX);
        float oy = toMeters(offsetY);

        // círculos (já com offset aplicado)
        Vector2 circleOffset1 = isHorizontal
            ? new Vector2(toMeters(-halfLength + radius) + ox, oy)
            : new Vector2(ox, toMeters(-halfLength + radius) + oy);

        Vector2 circleOffset2 = isHorizontal
            ? new Vector2(toMeters(halfLength - radius) + ox, oy)
            : new Vector2(ox, toMeters(halfLength - radius) + oy);

        // edges (já com offset aplicado)
        Vector2 edgeStart1 = isHorizontal
            ? new Vector2(toMeters(-halfLength + radius) + ox, toMeters(radius) + oy)
            : new Vector2(toMeters(-radius) + ox, toMeters(-halfLength + radius) + oy);

        Vector2 edgeEnd1 = isHorizontal
            ? new Vector2(toMeters(halfLength - radius) + ox, toMeters(radius) + oy)
            : new Vector2(toMeters(-radius) + ox, toMeters(halfLength - radius) + oy);

        Vector2 edgeStart2 = isHorizontal
            ? new Vector2(toMeters(-halfLength + radius) + ox, toMeters(-radius) + oy)
            : new Vector2(toMeters(radius) + ox, toMeters(-halfLength + radius) + oy);

        Vector2 edgeEnd2 = isHorizontal
            ? new Vector2(toMeters(halfLength - radius) + ox, toMeters(-radius) + oy)
            : new Vector2(toMeters(radius) + ox, toMeters(halfLength - radius) + oy);

        // círculos
        CircleShape circle1 = new CircleShape();
        circle1.setRadius(toMeters(radius));
        circle1.setPosition(circleOffset1);
        body.createFixture(createFixture(circle1, density, friction, restitution, category, mask));
        circle1.dispose();

        CircleShape circle2 = new CircleShape();
        circle2.setRadius(toMeters(radius));
        circle2.setPosition(circleOffset2);
        body.createFixture(createFixture(circle2, density, friction, restitution, category, mask));
        circle2.dispose();

        // edges
        EdgeShape edge1 = new EdgeShape();
        edge1.set(edgeStart1, edgeEnd1);
        body.createFixture(createFixture(edge1, density, friction, restitution, category, mask));
        edge1.dispose();

        EdgeShape edge2 = new EdgeShape();
        edge2.set(edgeStart2, edgeEnd2);
        body.createFixture(createFixture(edge2, density, friction, restitution, category, mask));
        edge2.dispose();
    }

    /**
     * Cria e anexa uma fixture circular a uma body com offset.
     *
     * @param body    Body de destino
     * @param radius  Raio da shape (em pixels)
     * @param offsetX Offset relativo no eixo X (em pixels)
     * @param offsetY Offset relativo no eixo Y (em pixels)
     */
    private static void createCircleFixture(
        Body body,
        float radius,
        float offsetX,
        float offsetY,
        float density,
        float friction,
        float restitution,
        short category,
        short mask
    ) {
        CircleShape shape = createCircleShape(
            radius,
            offsetX,
            offsetY
        );
        body.createFixture(createFixture(
                shape,
                density,
                friction,
                restitution,
                category,
                mask
            )
        );
        shape.dispose();
    }


    private static void createEdge(
        Body body,
        Vector2 start,
        Vector2 end,
        float density,
        float friction,
        float restitution,
        short category,
        short mask
    ) {
        EdgeShape edge = new EdgeShape();
        edge.set(
            start,
            end
        );

        body.createFixture(
            createFixture(
                edge,
                density,
                friction,
                restitution,
                category,
                mask
            )
        );
        edge.dispose();
    }

    /**
     * Cria uma shape de círculo
     *
     * @param height altura da fixture em pixels
     * @param width  largura da fixture em pixels
     * @param rX     posição relativa à body no eixo X
     * @param rY     posição relativa à body no eixo Y
     */
    public static PolygonShape createBoxShape(
        float width,
        float height,
        float rX,
        float rY
    ) {
        PolygonShape shape = new PolygonShape();

        shape.setAsBox(
            toMeters(width / 2),
            toMeters(height / 2),
            new Vector2(
                toMeters(rX),
                toMeters(rY)
            ),
            0
        );

        return shape;
    }

    /**
     * Encapsulamento da criação de uma fixture
     *
     * @param friction     Fricção da fixture
     * @param density      Densidade da fixture
     * @param restitution  Restituição da fixture
     * @param shape        Formato do corpo da fixture
     * @param categoryBits O que a fixture é dentro do sistema de colisão
     * @param maskBits     Com o que a fixture pode colidir dentro do sistema de colisão
     */
    public static FixtureDef createFixture(
        Shape shape,
        float density,
        float friction,
        float restitution,
        short categoryBits,
        short maskBits
    ) {
        FixtureDef fixtureDef = new FixtureDef();
        fixtureDef.shape = shape;
        fixtureDef.density = density;
        fixtureDef.friction = friction;
        fixtureDef.restitution = restitution;

        fixtureDef.filter.categoryBits = categoryBits;
        fixtureDef.filter.maskBits = maskBits;

        return fixtureDef;
    }

}


package official.sketchbook.engine.components.physics;

import com.badlogic.gdx.math.Vector2;

/** O que a correção precisa saber da física. Nenhum tipo do Box2D aparece aqui. */
public interface CorrectableBody {
    boolean available();

    /** Ângulo (rad) do referencial: o veículo, se houver, senão o próprio corpo. */
    float frameAngle();

    /** Centro e meias-dimensões do corpo nos eixos right/up. */
    boolean measure(Vector2 right, Vector2 up, Vector2 outCenter, Vector2 outHalf);

    /** true se há um sólido entre os pontos. outNormal pode ser null. */
    boolean cast(Vector2 from, Vector2 to, Vector2 outNormal);

    /** Velocidade relativa ao referencial. */
    void relativeVelocity(Vector2 out);

    /** Desloca o corpo e zera a velocidade relativa contrária ao deslocamento. */
    void shift(Vector2 offset);
}

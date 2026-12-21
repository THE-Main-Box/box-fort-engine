package official.sketchbook.game.components_related.interfaces.interaction;

import com.badlogic.gdx.math.Vector2;

/** Segmento em metros no mundo físico. Suportes móveis informam a velocidade no ponto de contato. */
public interface Climbable extends InteractableObjectII {
    void endpoints(Vector2 bottom, Vector2 top);

    default void velocityAt(Vector2 position, Vector2 result) {
        result.setZero();
    }
}

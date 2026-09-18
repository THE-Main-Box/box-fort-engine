package official.sketchbook.game.components_related.interfaces.dock;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.util.enumerators.Direction;

import java.util.List;

public interface DockingPart {

    String TYPE_KEY = "docking_part";

    Dockable getOwner();

    /// Pontos de solda (weld) em coordenadas locais ao body do node, em metros
    List<Vector2> getWeldPoints();

    /// Orienta??o deste ponto de dock ? reflete a dire??o "de fora" que ele aceita conex?o
    Direction getOrientation();

    Transform getTransform();

    /**
     * Valida??o default: compara dimens?es (iguais) e orienta??o
     * (precisa ser oposta ? um encaixa "de frente" no outro).
     * Depende de `this` e do `other`, por isso ? default, n?o est?tico.
     */
    default boolean isCompatibleWith(DockingPart other) {
        if (other == null) return false;

        boolean sameDimensions =
            this.getTransform().dimensions.x == other.getTransform().dimensions.x &&
                this.getTransform().dimensions.y == other.getTransform().dimensions.y;

        boolean oppositeOrientation =
            this.getOrientation() == other.getOrientation().getOpposite();

        return sameDimensions && oppositeOrientation;
    }
}

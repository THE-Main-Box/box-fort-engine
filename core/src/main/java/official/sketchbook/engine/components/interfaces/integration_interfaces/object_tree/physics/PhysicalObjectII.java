package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;

import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.update.UpdatableObject;
import official.sketchbook.engine.components.physics.PhysicsComponent;

public interface PhysicalObjectII extends UpdatableObject {

    /// Callback de sincronização de dados de coordenadas
    void onObjectAndBodyPosSync();

    /// Garante que tenhamos um meio de obter as dimensões e posição
    Transform getTransform();

    /// Garante que teremos um componente de física
    PhysicsComponent getPhysicsC();

    /// Garante que tenhamos uma body
    Body getBody();
}

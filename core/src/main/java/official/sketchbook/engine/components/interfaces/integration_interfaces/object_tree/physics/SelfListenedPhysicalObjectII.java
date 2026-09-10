package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;

import com.badlogic.gdx.physics.box2d.Contact;
import com.badlogic.gdx.physics.box2d.ContactImpulse;
import com.badlogic.gdx.physics.box2d.Manifold;
import official.sketchbook.engine.util.helper.object.GameObjectTag;

public interface SelfListenedPhysicalObjectII {
    void beginContact(Contact contact, GameObjectTag tagA, GameObjectTag tagB);

    void endContact(Contact contact, GameObjectTag tagA, GameObjectTag tagB);

    void preSolve(Contact contact, Manifold oldManifold, GameObjectTag tagA, GameObjectTag tagB);

    void postSolve(Contact contact, ContactImpulse impulse, GameObjectTag tagA, GameObjectTag tagB);
}

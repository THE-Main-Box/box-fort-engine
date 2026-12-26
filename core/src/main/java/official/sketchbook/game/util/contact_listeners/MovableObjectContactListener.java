package official.sketchbook.game.util.contact_listeners;

import com.badlogic.gdx.physics.box2d.Contact;
import com.badlogic.gdx.physics.box2d.ContactImpulse;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.MovableObjectII;
import official.sketchbook.engine.util.contact_listener.ContactActions;
import official.sketchbook.engine.util.contact_listener.MultiContactListener;
import official.sketchbook.engine.util.helper.body.BodyTagHelper;
import official.sketchbook.game.components_related.physics.StepUpComponent;

import java.util.HashMap;

/** Only the current contact loses friction. Other fixtures keep their material properties. */
public final class MovableObjectContactListener implements MultiContactListener.SolverObserver {
    // LibGDX reuses the Contact wrapper across different fixture pairs.
    private record Pair(Fixture a, int childA, Fixture b, int childB) {
        Pair(Contact c) { this(c.getFixtureA(), c.getChildIndexA(), c.getFixtureB(), c.getChildIndexB()); }
    }

    private final HashMap<Pair, Float> original = new HashMap<>();

    private static boolean movable(Fixture fixture) {
        var tag = BodyTagHelper.resolveTag(fixture);
        return tag != null && tag.owner instanceof MovableObjectII;
    }

    private static boolean lifting(Fixture actor, Fixture surface) {
        var tag = BodyTagHelper.getFromBodyTag(actor);
        return tag != null && tag.owner instanceof StepUpComponent.User user
            && user.getStepUpC().liftingAgainst(surface);
    }

    @Override public void beforeSolve(Contact contact) {
        if (!contact.isEnabled() || !contact.isTouching()) return;
        var a = contact.getFixtureA();
        var b = contact.getFixtureB();
        if (a.isSensor() || b.isSensor() || contact.getFriction() == 0) return;
        boolean step = lifting(a,b) || lifting(b,a);
        if (!step && (!(movable(a) || movable(b)) || !ContactActions.isSideContact(contact))) return;
        original.putIfAbsent(new Pair(contact),contact.getFriction());
        contact.setFriction(0);
    }

    @Override public void afterSolve(Contact contact, ContactImpulse impulse) {
        if (original.isEmpty()) return;
        var friction = original.remove(new Pair(contact));
        if (friction != null) contact.setFriction(friction);
    }
}

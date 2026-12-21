package official.sketchbook.game.util.contact_listeners;

import com.badlogic.gdx.physics.box2d.Contact;
import com.badlogic.gdx.physics.box2d.ContactImpulse;
import com.badlogic.gdx.physics.box2d.Manifold;
import official.sketchbook.game.components_related.interfaces.vehicle.VehiclePassenger;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;
import official.sketchbook.engine.util.contact_listener.MultiContactListener;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.object.GameObjectTag;

import static official.sketchbook.engine.util.helper.body.BodyTagHelper.getFromFixtureTag;

public class VehicleContactListener implements MultiContactListener.SubContactListener {

    @Override
    public void beginContact(Contact contact, GameObjectTag tagA, GameObjectTag tagB) {
        handle(contact, tagA, tagB, true);
    }

    @Override
    public void endContact(Contact contact, GameObjectTag tagA, GameObjectTag tagB) {
        handle(contact, tagA, tagB, false);
    }

    @Override
    public void preSolve(Contact contact, Manifold oldManifold, GameObjectTag tagA, GameObjectTag tagB) {
    }

    @Override
    public void postSolve(Contact contact, ContactImpulse impulse, GameObjectTag tagA, GameObjectTag tagB) {
    }

    private void handle(Contact contact, GameObjectTag tagA, GameObjectTag tagB, boolean entering) {
        if (!tryHandle(contact, tagA, tagB, entering)) {
            tryHandle(contact, tagB, tagA, entering);
        }
    }

    private boolean tryHandle(Contact contact, GameObjectTag sectionTag, GameObjectTag passengerTag, boolean entering) {
        if (sectionTag == null || passengerTag == null) return false;

        // Validamos o tipo da tag pra garantir o tipo correto
        if (sectionTag.type != ObjectType.VEHICLE) return false;

        // Se não for uma seção de um veiculo
        if (!(sectionTag.owner instanceof VehicleSection)) return false;

        // Se ele tiver area interna
        if (!((VehicleSection) sectionTag.owner).hasInternalArea()) return false;

        // O passageiro precisa ser um VehiclePassenger
        if (!(passengerTag.owner instanceof VehiclePassenger)) return false;

        // Verificamos se a fixture que colidiu é o sensor de área seca
        GameObjectTag fixtureTag = getFromFixtureTag(contact.getFixtureA());
        if (fixtureTag == null || fixtureTag.type != ObjectType.DYNAMIC_INTERNAL_AREA)
            fixtureTag = getFromFixtureTag(contact.getFixtureB());
        if (fixtureTag == null || fixtureTag.type != ObjectType.DYNAMIC_INTERNAL_AREA) return false;

        VehiclePassenger passenger = (VehiclePassenger) passengerTag.owner;
        VehicleSection section = (VehicleSection) sectionTag.owner;

        passenger.getVehiclePassengerPhysicsC().dryAreaContact(section,entering);
        return true;
    }
}

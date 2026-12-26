package official.sketchbook.engine.util.contact_listener;

import com.badlogic.gdx.physics.box2d.Contact;
import com.badlogic.gdx.physics.box2d.ContactImpulse;
import com.badlogic.gdx.physics.box2d.ContactListener;
import com.badlogic.gdx.physics.box2d.Manifold;
import official.sketchbook.engine.util.helper.object.GameObjectTag;

import java.util.HashMap;
import java.util.Map;

import static official.sketchbook.engine.util.helper.body.BodyTagHelper.getFromBodyTag;


public class MultiContactListener implements ContactListener {
    // Usando um HashMap para armazenar os listeners, onde a chave é uma String (ou qualquer tipo único)
    private final Map<String, SubContactListener> listeners = new HashMap<>();

    // Solver observers also see terrain and other bodies without gameplay tags.
    public interface SolverObserver {
        void beforeSolve(Contact contact);
        void afterSolve(Contact contact, ContactImpulse impulse);
    }
    private final java.util.ArrayList<SolverObserver> observers = new java.util.ArrayList<>();
    public void observeSolver(SolverObserver observer) { observers.add(observer); }

    // Adiciona um listener com uma chave única
    public void addListener(String key, SubContactListener listener) {
        listeners.put(key, listener);
    }

    // Remove um listener pelo chave
    public void removeListener(String key) {
        listeners.remove(key);
    }

    @Override
    public void beginContact(Contact contact) {
        GameObjectTag tagA = getFromBodyTag(contact.getFixtureA());
        GameObjectTag tagB = getFromBodyTag(contact.getFixtureB());
        if (tagA == null || tagB == null) return;
        for (Map.Entry<String, SubContactListener> entry : listeners.entrySet()) {
            entry.getValue().beginContact(contact, tagA, tagB);
        }
    }

    @Override
    public void endContact(Contact contact) {
        GameObjectTag tagA = getFromBodyTag(contact.getFixtureA());
        GameObjectTag tagB = getFromBodyTag(contact.getFixtureB());
        if (tagA == null || tagB == null) return;
        for (Map.Entry<String, SubContactListener> entry : listeners.entrySet()) {
            entry.getValue().endContact(contact, tagA, tagB);
        }
    }

    @Override
    public void preSolve(Contact contact, Manifold oldManifold) {
        GameObjectTag tagA = getFromBodyTag(contact.getFixtureA());
        GameObjectTag tagB = getFromBodyTag(contact.getFixtureB());
        if (tagA != null && tagB != null) {
            for (Map.Entry<String, SubContactListener> entry : listeners.entrySet()) {
                entry.getValue().preSolve(contact, oldManifold, tagA, tagB);
            }
        }
        // Solver observers also handle contacts with untagged terrain.
        for (int i=0;i<observers.size();i++) observers.get(i).beforeSolve(contact);
    }

    @Override
    public void postSolve(Contact contact, ContactImpulse impulse) {
        for (int i=0;i<observers.size();i++) observers.get(i).afterSolve(contact,impulse);
        GameObjectTag tagA = getFromBodyTag(contact.getFixtureA());
        GameObjectTag tagB = getFromBodyTag(contact.getFixtureB());
        if (tagA == null || tagB == null) return;
        for (Map.Entry<String, SubContactListener> entry : listeners.entrySet()) {
            entry.getValue().postSolve(contact, impulse, tagA, tagB);
        }
    }

    public boolean existListener(String key) {
        return listeners.containsKey(key);
    }

    public interface SubContactListener{
        /**
         * @param contact contato
         * @param tagA tag A vinda da body
         * @param tagB tag B vinda da body
         */
        void beginContact(Contact contact, GameObjectTag tagA, GameObjectTag tagB);

        /**
         * @param contact contato
         * @param tagA tag A vinda da body
         * @param tagB tag B vinda da body
         */
        void endContact(Contact contact, GameObjectTag tagA, GameObjectTag tagB);

        /**
         * @param contact contato
         * @param tagA tag A vinda da body
         * @param tagB tag B vinda da body
         */
        void preSolve(Contact contact, Manifold oldManifold, GameObjectTag tagA, GameObjectTag tagB);

        /**
         * @param contact contato
         * @param tagA tag A vinda da body
         * @param tagB tag B vinda da body
         */
        void postSolve(Contact contact, ContactImpulse impulse, GameObjectTag tagA, GameObjectTag tagB);
    }
}

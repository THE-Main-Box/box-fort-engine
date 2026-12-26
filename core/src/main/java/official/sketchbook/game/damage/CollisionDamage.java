package official.sketchbook.game.damage;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.util.contact_listener.MultiContactListener;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;

import java.util.HashMap;
import java.util.Map;

/** One observer per world. LibGDX reuses the Contact wrapper between callbacks. */
public final class CollisionDamage implements MultiContactListener.SolverObserver, DamageDealer {
    public record Settings(float minimumSpeed,float damagePerSpeed) {
        public Settings {
            if (!Float.isFinite(minimumSpeed) || minimumSpeed<0 ||
                !Float.isFinite(damagePerSpeed) || damagePerSpeed<0)
                throw new IllegalArgumentException("Invalid impact settings");
        }
    }

    private record Pair(Fixture a,int childA,Fixture b,int childB) {
        Pair(Contact c) { this(c.getFixtureA(),c.getChildIndexA(),c.getFixtureB(),c.getChildIndexB()); }
    }
    private record Point(Pair pair,int index) {}
    private record Impact(float speed, DamageReceiver a, DamageReceiver b) {}
    private final Map<Point,Impact> pending=new HashMap<>();
    private final Map<Pair,Impact> confirmed=new HashMap<>();
    private final DamageBuffer buffer;
    private Settings settings;

    public CollisionDamage(DamageBuffer buffer, Settings settings) {
        this.buffer=buffer;
        this.settings=settings;
    }

    public void configure(Settings settings) { this.settings=java.util.Objects.requireNonNull(settings); }

    @Override public void beforeSolve(Contact contact) {
        if (!contact.isEnabled() || !contact.isTouching()) return;
        var a=contact.getFixtureA();
        var b=contact.getFixtureB();
        if (a.isSensor() || b.isSensor()) return;
        var manifold=contact.getWorldManifold();
        var normal=manifold.getNormal();
        Pair pair=null;
        if (!pending.isEmpty()) {
            pair=new Pair(contact);
            pending.remove(new Point(pair,0));
            pending.remove(new Point(pair,1));
        }
        for (int i=0;i<manifold.getNumberOfContactPoints();i++) {
            var p=manifold.getPoints()[i];
            float speed=a.getBody().getLinearVelocityFromWorldPoint(p).dot(normal)
                       -b.getBody().getLinearVelocityFromWorldPoint(p).dot(normal);
            if (!(speed>settings.minimumSpeed)) continue;
            var first=receiver(a,p);
            var second=receiver(b,p);
            if (first==second) continue;
            if (pair==null) pair=new Pair(contact);
            pending.put(new Point(pair,i),new Impact(speed,first,second));
        }
    }

    @Override public void afterSolve(Contact contact, ContactImpulse impulse) {
        if (pending.isEmpty() || !contact.isEnabled()) return;
        var pair=new Pair(contact);
        var impulses=impulse.getNormalImpulses();
        for (int i=0;i<impulse.getCount();i++) {
            var hit=pending.remove(new Point(pair,i));
            if (hit!=null && impulses[i]>0)
                confirmed.merge(pair,hit,(old,next)->old.speed>=next.speed ? old : next);
        }
    }

    /** Called after World.step, when callbacks can safely change gameplay state. */
    public void finishStep() {
        pending.clear();
        for (var hit:confirmed.values()) {
            var config=new Damage.Config((hit.speed-settings.minimumSpeed)*settings.damagePerSpeed);
            if (hit.a!=null) buffer.add(new Damage.Instant(config,this,hit.a));
            if (hit.b!=null) buffer.add(new Damage.Instant(config,this,hit.b));
        }
        confirmed.clear();
    }

    @Override public void onDamageDeal(Damage.Hit hit) {}

    private static DamageReceiver receiver(Fixture fixture,Vector2 point) {
        if (fixture.getUserData() instanceof GameObjectTag tag && tag.owner instanceof DamageReceiver r) return r;
        if (!(fixture.getBody().getUserData() instanceof GameObjectTag tag)) return null;
        if (tag.owner instanceof DamageReceiver r) return r;
        if (!(tag.owner instanceof SubmarineNode node)) return null;
        // Custom exterior polygons belong to the node. Pick the nearest section in body space.
        var local=fixture.getBody().getLocalPoint(point);
        float best=Float.POSITIVE_INFINITY;
        SubmarinePart nearest=null;
        for (var part:node.getPhysicalParts()) {
            if (!part.isBoundsCalculated()) continue;
            float dx=Math.max(0,Math.abs(local.x-part.getCenterX())-part.getWidth()/2);
            float dy=Math.max(0,Math.abs(local.y-part.getCenterY())-part.getHeight()/2);
            float distance=dx*dx+dy*dy;
            if (distance<best) {
                best=distance;
                nearest=part;
            }
        }
        return nearest;
    }
}

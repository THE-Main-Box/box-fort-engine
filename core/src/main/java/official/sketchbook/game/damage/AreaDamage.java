package official.sketchbook.game.damage;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;

/** The query captures the origin and spatial index. Repeated fixtures count as one receiver. */
public final class AreaDamage extends Damage {
    public interface Query {
        void within(float radius, Consumer<DamageReceiver> visit);
    }

    private final Query query;
    private final float speed, limit;
    private float radius;
    private final Set<DamageReceiver> reached=Collections.newSetFromMap(new IdentityHashMap<>());

    public AreaDamage(Config config, DamageDealer dealer, Query query,float speed,float limit) {
        super(config,dealer);
        if (!(speed>0 && limit>0 && Float.isFinite(speed) && Float.isFinite(limit)))
            throw new IllegalArgumentException("Invalid expansion");
        this.speed=speed;
        this.limit=limit;
        this.query=java.util.Objects.requireNonNull(query);
    }

    @Override protected boolean update(float delta) {
        radius=Math.min(limit,radius+speed*delta);
        query.within(radius,receiver->{ if (reached.add(receiver)) apply(receiver,1); });
        return radius>=limit;
    }
}

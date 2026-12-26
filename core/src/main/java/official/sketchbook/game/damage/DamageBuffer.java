package official.sketchbook.game.damage;

import java.util.ArrayDeque;

/** Owned by one physics world. Damage triggered by callbacks waits for the next update. */
public final class DamageBuffer {
    private final ArrayDeque<Damage> pending=new ArrayDeque<>();

    public void add(Damage damage) { pending.addLast(damage); }

    public void update(float delta) {
        if (!(delta>0 && Float.isFinite(delta))) return;
        for (int n=pending.size();n>0;n--) {
            var effect=pending.removeFirst();
            if (!effect.update(delta)) pending.addLast(effect);
        }
    }

    public void clear() { pending.clear(); }
}

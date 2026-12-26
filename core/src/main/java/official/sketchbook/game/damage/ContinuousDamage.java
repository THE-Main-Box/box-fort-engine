package official.sketchbook.game.damage;

/** Config.amount is damage per second. Clamp the final tick to the remaining duration. */
public final class ContinuousDamage extends Damage.Instant {
    private float remaining;

    public ContinuousDamage(Config rate, DamageDealer dealer, DamageReceiver receiver,float seconds) {
        super(rate,dealer,receiver);
        if (!Float.isFinite(seconds) || seconds<=0) throw new IllegalArgumentException("Invalid duration");
        remaining=seconds;
    }

    @Override protected boolean update(float delta) {
        apply(target,Math.min(remaining,delta));
        remaining-=delta;
        return remaining<=0;
    }
}

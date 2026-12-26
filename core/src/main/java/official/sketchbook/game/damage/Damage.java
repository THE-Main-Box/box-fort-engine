package official.sketchbook.game.damage;

import java.util.Objects;

/** One application. Effects return true once the buffer can discard them. */
public abstract class Damage {
    public record Config(float amount) {
        public Config {
            if (!Float.isFinite(amount) || amount<0) throw new IllegalArgumentException("Invalid damage");
        }
    }

    public record Hit(DamageDealer dealer, DamageReceiver receiver, Config config, float applied) {}

    protected final Config config;
    private final DamageDealer dealer;

    protected Damage(Config config, DamageDealer dealer) {
        this.config=Objects.requireNonNull(config);
        this.dealer=Objects.requireNonNull(dealer);
    }

    protected abstract boolean update(float delta);

    public static class Instant extends Damage {
        protected final DamageReceiver target;

        public Instant(Config config, DamageDealer dealer, DamageReceiver target) {
            super(config,dealer);
            this.target=Objects.requireNonNull(target);
        }

        @Override protected boolean update(float delta) {
            apply(target,1);
            return true;
        }
    }

    protected final void apply(DamageReceiver receiver,float factor) {
        var life=receiver.life();
        if (life==null || !life.enabled() || life.value()<=life.min()) return;
        float amount=Math.min(life.value()-life.min(),config.amount*factor);
        if (amount<=0) return;
        life.add(-amount);
        var hit=new Hit(dealer,receiver,config,amount);
        receiver.onDamageReceive(hit);
        dealer.onDamageDeal(hit);
    }
}

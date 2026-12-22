package official.sketchbook.engine.components.objects;

/** Interpolação linear em segundos, sem acumular arredondamentos no valor de saída. */
public final class LinearTransition {
    private float target;
    private double remaining;
    private double rate;

    public void start(float current, float target, float seconds) {
        if (!Float.isFinite(seconds) || seconds < 0 || !Float.isFinite(current) || !Float.isFinite(target))
            throw new IllegalArgumentException("Invalid transition");
        this.target = target;
        remaining = current == target ? 0 : seconds;
        rate = remaining > 0 ? ((double)target - current) / remaining : 0;
    }

    public boolean running() { return remaining > 0; }
    public float target() { return target; }
    public float remainingSeconds() { return (float)remaining; }

    public float advance(float delta) {
        if (delta > 0) remaining = Math.max(0, remaining - delta);
        return running() ? (float)(target - rate * remaining) : target;
    }
}

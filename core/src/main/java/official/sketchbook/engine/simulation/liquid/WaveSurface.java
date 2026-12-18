package official.sketchbook.engine.simulation.liquid;

import official.sketchbook.engine.components.sys_utils.system_utilitary.UpdateRateLimiter;

import java.util.Arrays;

import static com.badlogic.gdx.math.MathUtils.clamp;
import static official.sketchbook.PhysicsConfiguration.Waves.*;

/** Grade em pixels do mundo. Cada coluna só se desloca no eixo vertical. */
public final class WaveSurface {
    private static final float IMPACT_FALLOFF = 1f / (IMPACT_RADIUS + 1);
    private final UpdateRateLimiter clock = new UpdateRateLimiter(UPDATES_PER_SECOND, true);
    private final float dt = clock.getInterval();
    private final float origin, level, spacing, limit, maxSpeed, coupling, damping;
    private final float[] height, velocity, pending;
    private final int last;
    private int firstActive, lastActive;

    public WaveSurface(float x, float y, float width, int spacingPx, float amplitude,
                       float propagationSpeed, float damping) {
        if (!(width > 0 && spacingPx > 0 && amplitude > 0 && propagationSpeed > 0 && damping >= 0)
            || !Float.isFinite(width + amplitude + propagationSpeed + damping)) {
            throw new IllegalArgumentException("Parâmetros de onda inválidos");
        }
        origin = x;
        level = y;
        limit = amplitude;
        maxSpeed = limit * MAX_SPEED_PER_AMPLITUDE;
        last = (int) Math.ceil(width / spacingPx);
        spacing = width / last;
        float frequency = Math.min(propagationSpeed / spacing, MAX_COURANT / dt);
        coupling = frequency * frequency;
        this.damping = 1f / (1f + damping * dt);
        height = new float[last + 1];
        velocity = new float[height.length];
        pending = new float[height.length];
        firstActive = height.length;
        lastActive = -1;
    }

    public boolean isActive() { return firstActive <= lastActive; }
    public int size() { return height.length; }
    public float x(int i) { return origin + i * spacing; }
    public float y(int i) { return level + height[i]; }
    public float amplitude() { return limit; }

    public int segmentAt(float worldX) {
        return clamp((int) ((worldX - origin) / spacing), 0, last - 1);
    }

    public float getSurfaceY(float worldX) {
        if (!isActive()) return level;
        float index = clamp((worldX - origin) / spacing, 0f, last);
        int i = Math.min((int) index, last - 1);
        return y(i) + (height[i + 1] - height[i]) * (index - i);
    }

    /** Os impactos só alteram as alturas no próximo passo físico. */
    public void disturb(float worldX, float speedPx) {
        if (!Float.isFinite(worldX) || !Float.isFinite(speedPx) || speedPx == 0) return;
        int center = Math.round((worldX - origin) / spacing);
        if (center < 0 || center > last) return;
        int from = Math.max(0, center - IMPACT_RADIUS);
        int to = Math.min(last, center + IMPACT_RADIUS);
        firstActive = Math.min(firstActive, from);
        lastActive = Math.max(lastActive, to);
        for (int i = from; i <= to; i++) {
            pending[i] += speedPx * (1f - Math.abs(i - center) * IMPACT_FALLOFF);
        }
    }

    /** A velocidade assinada inverte a crista e o vale ao trocar de direção. */
    public void addWake(float left, float right, float speedPx, float response, float delta) {
        if (Math.abs(speedPx) < MIN_WAKE_SPEED_PX || !(delta > 0) || right <= left) return;
        float impulse = speedPx * response * WAKE_STRENGTH * Math.min(delta, MAX_DELTA_SECONDS);
        disturb(left, -impulse);
        disturb(right, impulse);
    }

    public void update(float delta) {
        if (!isActive()) return;
        int steps = clock.consumeFixedSteps(delta, MAX_DELTA_SECONDS);
        for (int i = 0; i < steps && isActive(); i++) step();
    }

    private void step() {
        // A influência alcança no máximo uma coluna vizinha por passo.
        int from = Math.max(0, firstActive - 1);
        int to = Math.min(last, lastActive + 1);
        float left = height[Math.max(0, from - 1)];
        boolean moving = false;
        for (int i = from; i <= to; i++) {
            // Guarda a altura anterior para que a ordem de escrita não afete a propagação.
            float h = height[i];
            float right = height[Math.min(last, i + 1)];
            float acceleration = coupling * (left + right - 2 * h) - RESTORING * h;
            left = h;
            float v = clamp((velocity[i] + pending[i] + dt * acceleration) * damping, -maxSpeed, maxSpeed);
            pending[i] = 0;
            h += v * dt;
            if (Math.abs(h) > limit) {
                h = Math.copySign(limit, h);
                v = 0;
            }
            height[i] = h;
            velocity[i] = v;
            if (Math.abs(h) > SLEEP_HEIGHT_PX || Math.abs(v) > SLEEP_SPEED_PX) moving = true;
        }
        if (!moving) {
            Arrays.fill(height, from, to + 1, 0);
            Arrays.fill(velocity, from, to + 1, 0);
            clock.reset();
        }
        firstActive = moving ? from : height.length;
        lastActive = moving ? to : -1;
    }
}

package official.sketchbook.engine.simulation.liquid;

import java.util.Arrays;

/** Alturas em pixels do mundo. Só a velocidade vertical varia em cada coluna. */
public final class WaveSurface {
    private static final float STEP = 1f / 120f;
    private static final float RESTORING = 24f;
    private final float origin, level, spacing, limit, coupling, damping;
    private final float[] height, velocity, pending;
    private float accumulator;
    private boolean active;

    public WaveSurface(float x, float y, float width, int spacingPx, float amplitude,
                       float speedPx, float damping) {
        if (!(width > 0 && spacingPx > 0 && amplitude > 0 && speedPx > 0 && damping >= 0)
            || !Float.isFinite(width + amplitude + speedPx + damping)) {
            throw new IllegalArgumentException("Parâmetros de onda inválidos");
        }
        origin = x;
        level = y;
        limit = amplitude;
        int segments = (int) Math.ceil(width / spacingPx);
        spacing = width / segments;
        // Mantém a propagação abaixo do limite de estabilidade ao refinar a grade.
        float frequency = Math.min(speedPx / spacing, 0.85f / STEP);
        coupling = frequency * frequency;
        this.damping = 1f / (1f + damping * STEP);
        height = new float[segments + 1];
        velocity = new float[height.length];
        pending = new float[height.length];
    }

    public boolean isActive() { return active; }
    public int size() { return height.length; }
    public float x(int i) { return origin + i * spacing; }
    public float y(int i) { return level + height[i]; }
    public float amplitude() { return limit; }

    public int segmentAt(float worldX) {
        return Math.max(0, Math.min(height.length - 2, (int) ((worldX - origin) / spacing)));
    }

    public float getSurfaceY(float worldX) {
        float index = Math.max(0, Math.min(height.length - 1, (worldX - origin) / spacing));
        int i = Math.min((int) index, height.length - 2);
        return level + height[i] + (height[i + 1] - height[i]) * (index - i);
    }

    /** Acumula impactos sem alterar a superfície consultada pelos demais corpos. */
    public void disturb(float worldX, float speedPx) {
        if (!Float.isFinite(worldX) || !Float.isFinite(speedPx) || speedPx == 0) return;
        int center = Math.round((worldX - origin) / spacing);
        if (center < 0 || center >= height.length) return;
        for (int i = Math.max(0, center - 3); i <= Math.min(height.length - 1, center + 3); i++) {
            pending[i] += speedPx * (1f - Math.abs(i - center) * 0.25f);
        }
        active = true;
    }

    public void update(float delta) {
        if (!active || !(delta > 0)) return;
        accumulator += Math.min(delta, 0.1f);
        while (active && accumulator >= STEP) {
            accumulator -= STEP;
            step();
        }
    }

    private void step() {
        int last = height.length - 1;
        float maxSpeed = limit * 16f;
        // Todas as velocidades consultam as alturas do mesmo instante.
        for (int i = 0; i <= last; i++) {
            float h = height[i];
            float laplacian = height[Math.max(0, i - 1)] + height[Math.min(last, i + 1)] - 2 * h;
            float v = (velocity[i] + pending[i] + STEP * (coupling * laplacian - RESTORING * h)) * damping;
            velocity[i] = Math.max(-maxSpeed, Math.min(maxSpeed, v));
            pending[i] = 0;
        }
        active = false;
        for (int i = 0; i <= last; i++) {
            float h = height[i] + velocity[i] * STEP;
            if (Math.abs(h) > limit) {
                h = Math.copySign(limit, h);
                velocity[i] = 0;
            }
            height[i] = h;
            if (Math.abs(h) > 0.01f || Math.abs(velocity[i]) > 0.05f) active = true;
        }
        if (!active) {
            Arrays.fill(height, 0);
            Arrays.fill(velocity, 0);
            accumulator = 0;
        }
    }
}

package official.sketchbook.engine.components.physics;

import com.badlogic.gdx.math.Vector2;

/** Menor deslocamento no eixo "side" que libera o caminho no eixo "move". */
final class CornerSolver {
    static final float INSET = .008f, MARGIN = .005f;
    private static final int RAYS = 9, SCAN = 8, REFINE = 6;

    private final CorrectableBody body;
    private final Vector2 a = new Vector2(), b = new Vector2();

    CornerSolver(CorrectableBody body) { this.body = body; }

    /** @return 0 se o caminho já está livre, -1 se não há correção, senão o deslocamento. */
    float solve(Vector2 center, Vector2 move, Vector2 side,
                float halfMove, float halfSide, float reach, float max) {
        if (clear(center, move, side, halfMove, halfSide, reach, 0)) return 0;
        float blocked = 0;
        for (int i = 1; i <= SCAN; i++) {
            float free = max * i / SCAN;
            if (!clear(center, move, side, halfMove, halfSide, reach, free)) {
                blocked = free;
                continue;
            }
            for (int j = 0; j < REFINE; j++) {
                float mid = (blocked + free) * .5f;
                if (clear(center, move, side, halfMove, halfSide, reach, mid)) free = mid;
                else blocked = mid;
            }
            // os raios são recuados em INSET; o deslocamento precisa compensar
            return free + INSET + MARGIN;
        }
        return -1;
    }

    // Todo raio parte de um ponto comprovadamente livre: o Box2D ignora
    // a fixture onde o raio começa.
    private boolean clear(Vector2 c, Vector2 move, Vector2 side,
                          float halfMove, float halfSide, float reach, float offset) {
        float low = offset - halfSide + INSET, high = offset + halfSide - INSET;
        if (offset > 0 && (hits(c, side, 0, c, side, low) || hits(c, side, 0, c, side, high)))
            return false;
        for (int i = 0; i < RAYS; i++) {
            float u = low + (high - low) * i / (RAYS - 1);
            a.set(c).mulAdd(side, u);
            b.set(a).mulAdd(move, halfMove + reach);
            if (body.cast(a, b, null)) return false;
            if (offset > 0) {
                b.set(a).mulAdd(move, -(halfMove - INSET));
                if (body.cast(a, b, null)) return false;
            }
        }
        return true;
    }

    private boolean hits(Vector2 from, Vector2 axis, float start, Vector2 to, Vector2 toAxis, float end) {
        a.set(from).mulAdd(axis, start);
        b.set(to).mulAdd(toAxis, end);
        return body.cast(a, b, null);
    }
}

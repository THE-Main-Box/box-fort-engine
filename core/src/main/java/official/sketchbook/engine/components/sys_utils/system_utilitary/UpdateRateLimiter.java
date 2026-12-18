package official.sketchbook.engine.components.sys_utils.system_utilitary;


/// Controla a frequ�ncia de atualiza��o de um sistema, limitando execu��es por segundo.
/// Uso: chame shouldUpdate(delta) no in�cio do update — s� executa a l�gica se retornar true.
public class UpdateRateLimiter {

    private float timer = 0f;
    private float interval;
    private float lastElapsed = 0f; // tempo decorrido desde o último update
    private boolean active;

    public UpdateRateLimiter(float updatesPerSecond, boolean active) {
        setRate(updatesPerSecond);
        this.active = active;
    }

    /// Retorna true se já passou tempo suficiente para uma nova atualização
    public boolean shouldUpdate(float delta) {
        if (!active) {
            lastElapsed = delta;
            return true;
        }

        timer += delta;

        if (timer < interval) return false;

        lastElapsed = timer; // tempo real decorrido, não necessariamente igual ao interval
        timer = 0f;
        return true;
    }

    /** Consome intervalos completos e guarda a fração restante para a próxima atualização. */
    public int consumeFixedSteps(float delta, float maxDelta) {
        if (!(delta > 0) || !(maxDelta > 0) || !Float.isFinite(maxDelta)) return 0;
        if (!active) {
            lastElapsed = delta;
            return 1;
        }
        timer += Math.min(delta, maxDelta);
        int steps = 0;
        while (timer >= interval) {
            timer -= interval;
            steps++;
        }
        lastElapsed = steps * interval;
        return steps;
    }

    /// Tempo decorrido desde o último update — use como delta na simulação
    public float getElapsed() {
        return lastElapsed;
    }

    public void setRate(float updatesPerSecond) {
        if (!Float.isFinite(updatesPerSecond) || updatesPerSecond <= 0f)
            throw new IllegalArgumentException("updatesPerSecond deve ser maior que 0");
        this.interval = 1f / updatesPerSecond;
        this.timer = 0f;
    }

    public void setActive(boolean active) { this.active = active; }
    public void reset() { this.timer = 0f; }
    public boolean isActive() { return active; }
    public float getInterval() { return interval; }
}

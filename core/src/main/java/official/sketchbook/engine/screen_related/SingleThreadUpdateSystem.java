package official.sketchbook.engine.screen_related;

import official.sketchbook.AppConfiguration;
import official.sketchbook.engine.components.interfaces.update.UpdateSystem;

import static official.sketchbook.GameConfiguration.updateTimeScale;

public abstract class SingleThreadUpdateSystem implements UpdateSystem {
    /**
     * Contador fracionário acumulado por TIME_SCALE. Quando cruza 1.0,
     * dispara uma execução e desconta 1.0 — mesma ideia de um accumulator,
     * só que contando "quantidade de updates", não tempo. delta em si
     * nunca é alterado; cada execução recebe o delta real do LibGDX.
     */
    protected float executionCredit = 0f;

    protected int updates = 0;

    protected final BaseScreen screen;

    public SingleThreadUpdateSystem(
        BaseScreen screen
    ) {
        this.screen = screen;
    }

    @Override
    public void update(float delta) {
        executionCredit += updateTimeScale;

        // TIME_SCALE >= 1 (acelerado ou normal): pode disparar mais de
        // uma execução por chamada. TIME_SCALE < 1 (slowmotion): a
        // maioria das chamadas não acumula crédito suficiente e é pulada.
        while (executionCredit >= 1f) {
            executeUpdate(delta);
            executionCredit -= 1f;
        }
    }

    protected void executeUpdate(float delta) {

        screen.updateScreen(delta);
        updates++;
    }

    public int getUpdatesMetric() {
        return updates;
    }

    @Override
    public void resetUpdateMetric() {
        this.updates = 0;
    }

    @Override
    public void dispose() {
        executeDispose();
    }

    protected abstract void executeDispose();

}

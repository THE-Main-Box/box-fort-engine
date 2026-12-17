package official.sketchbook.game.components_related.player;

import official.sketchbook.engine.animation_rendering_related.TwoDObjectAnimationPlayer;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.sys_utils.system_utilitary.UpdateRateLimiter;
import official.sketchbook.game.gameObject_related.player.Player;

import static official.sketchbook.GameConfiguration.animationDefaultUpdateRate;
import static official.sketchbook.game.util.values.AnimationKeys.Entities.*;

public class PlayerAnimationControllerComponent implements Component {

    private Player player;
    private TwoDObjectAnimationPlayer currentAniPlayer;
    private final UpdateRateLimiter rateLimiter;

    private boolean disposed = false;

    public PlayerAnimationControllerComponent(Player player) {
        this.player = player;
        rateLimiter = new UpdateRateLimiter(
            animationDefaultUpdateRate,
            true
        );
    }


    @Override
    public void update(float delta) {

        if (!rateLimiter.shouldUpdate(delta)) return;

        currentAniPlayer = player.getAnimationRenderC().getLayers().get(0).aniPlayer;

        if (currentAniPlayer == null) return;

        currentAniPlayer.setAnimationSpeed(
            player.getLiquidInteractionC().isInLiquid()
                ? .5
                : 1
        );

        // Ordem de prioridade: Pulo > Queda > Corrida > Idle
        if (handleJumpAnimation(currentAniPlayer)) return;
        if (handleAirborneAnimation(currentAniPlayer)) return;
        if (handleRunAnimation(currentAniPlayer)) return;
        handleIdleAnimation(currentAniPlayer);

    }

    private boolean handleJumpAnimation(TwoDObjectAnimationPlayer ani) {
        float vy = player.getBody().getLinearVelocity().y;
        float stallStateValue =
            player.getLiquidInteractionC().isInLiquid()
                ? player.getJumpC().fallSpeedAfterJCancel / 5
                : player.getJumpC().fallSpeedAfterJCancel;

        // Só entramos aqui enquanto estivermos no ar
        if (!player.isOnGround()) {
            // 1) Subida plena: vy acima do threshold de stall
            if (vy > 0.15f) {
                ani.playAnimation(jump);
                ani.setAnimationLooping(false);
                ani.setAutoUpdateAni(false);
                ani.setAniTick(0);

                // 2) Stall (pico do salto): vy próximo de zero, dentro do intervalo [-t, +t]
            } else if (Math.abs(vy) <= stallStateValue) {
                ani.playAnimation(jump);
                ani.setAnimationLooping(false);
                ani.setAutoUpdateAni(false);
                ani.setAniTick(1);

                // 3) Queda: vy negativo além do stall threshold
            } else {
                ani.playAnimation(fall);
                ani.setAnimationLooping(false);
                ani.setAutoUpdateAni(false);
                ani.setAniTick(0);
            }

            return true;
        }

        // Quando tocar o chão, entramos no afterFall
        if (player.getJumpC().hasLanded() && !player.getMoveC().dataComponent.xAxis.isMoving()) {
            ani.playAnimation(afterFall);
            ani.setAnimationLooping(false);
            ani.setAutoUpdateAni(true);
            return true;
        }

        return false;
    }


    private boolean handleAirborneAnimation(TwoDObjectAnimationPlayer ani) {
        // só entra aqui se ainda não está no chão
        if (player.isOnGround()) return false;

        // se já tá tocando afterFall e não terminou, mantém
        if (ani.getCurrentAnimationKey().equals(afterFall)
            && !ani.isAnimationFinished()) {
            return true;
        }

        // queda livre normal (loop)
        if (player.getBody().getLinearVelocity().y < 0) {
            ani.playAnimation(fall);
            ani.setAnimationLooping(true);
            ani.setAutoUpdateAni(true);
        }

        return true;
    }

    private boolean handleRunAnimation(TwoDObjectAnimationPlayer animationPlayer) {
        if (!player.isOnGround() || !player.getMoveC().dataComponent.xAxis.isMoving() || isPlayingAfterFall(animationPlayer))
            return false;

        animationPlayer.setAutoUpdateAni(true);
        animationPlayer.playAnimation(run);

        return true;
    }

    private void handleIdleAnimation(TwoDObjectAnimationPlayer animationPlayer) {
        if (isPlayingAfterFall(animationPlayer)) return;

        animationPlayer.setAutoUpdateAni(true);
        animationPlayer.playAnimation(idle);
    }

    public boolean isPlayingAfterFall(TwoDObjectAnimationPlayer ani) {
        return ani.getCurrentAnimationKey().equals(afterFall)
            && !ani.isAnimationFinished();
    }

    @Override
    public void postUpdate() {

    }

    @Override
    public void initObject() {

    }

    @Override
    public void executeDispose() {

    }

    @Override
    public void nullifyReferences() {
        player = null;
        currentAniPlayer = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }
}

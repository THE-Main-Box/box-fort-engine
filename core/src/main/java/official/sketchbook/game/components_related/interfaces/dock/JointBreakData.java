
package official.sketchbook.game.components_related.interfaces.dock;

/**
 * Descreve uma quebra de joint de dock: quem quebrou, com quem, por quê e o quanto.
 * É o ponto único de rastreio/identificação de uma separação forçada, entregue a
 * {@link DockingPart#onJointBreak(JointBreakData)} dos DOIS lados (cada lado recebe
 * o evento do seu ponto de vista: local = o próprio ponto).
 * <p>
 * Não é undock: nenhum onUndocked é chamado numa quebra.
 *
 * @param local       ponto que está recebendo o evento
 * @param other      ponto do outro lado do dock quebrado
 * @param cause       motivo da quebra
 * @param errorMeters erro de âncora medido no momento da quebra, em metros (0 se a causa não for medida)
 */
public record JointBreakData(
    DockingPart local,
    DockingPart other,
    Cause cause,
    float errorMeters
) {

    public enum Cause {
        /// Este dock esticou além do limite (as âncoras se afastaram)
        STRETCH,
        FORCE,
        TORQUE,
        /// Outro dock do mesmo par de nodes quebrou, e este caiu junto
        PAIR_COLLAPSE,
        /// Pedido por outro sistema (dano, explosão etc.) via requestJointBreak
        EXTERNAL
    }

    /// O mesmo evento visto pelo outro lado do dock
    public JointBreakData mirrored() {
        return new JointBreakData(other, local, cause, errorMeters);
    }
}

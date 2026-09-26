package official.sketchbook.game.util.helper.body;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.helper.body.FixtureData;

/**
 * Calcula os dados derivados de um dock (weld point, extremidade, fixture sensora)
 * a partir dos dados que o CHAMADOR fornece — não decide tamanho de fixture nem
 * alcance de sensor por conta própria. Essa classe só faz a conta; quem decide o
 * conteúdo (dimensões, quanto a sensor deve alcançar) é quem chama, porque isso é
 * dado de geração de objeto, não responsabilidade de um helper geométrico.
 * <p>
 * "offset" é a posição do CENTRO da parte sólida do dock, no espaço do node
 * (mesmo referencial de FixtureData.offsetX/Y) — não a extremidade. A extremidade
 * e o weld point são derivados daqui; a fixture sensora usa as dimensões que o
 * chamador passar.
 */
public final class DockPlacement {

    public final FixtureData fixData;
    public final FixtureData triggerFixData;
    public final Vector2 orientation;
    public final Vector2 weldPoint;

    private DockPlacement(
        FixtureData fixData,
        FixtureData triggerFixData,
        Vector2 orientation,
        Vector2 weldPoint
    ) {
        this.fixData = fixData;
        this.triggerFixData = triggerFixData;
        this.orientation = orientation;
        this.weldPoint = weldPoint;
    }

    /**
     * @param offsetX          posição X do CENTRO da parte sólida do dock, no espaço do node (pixels)
     * @param offsetY          posição Y do CENTRO da parte sólida do dock, no espaço do node (pixels)
     * @param orientationX     componente X da direção "de fora" do dock (será normalizado)
     * @param orientationY     componente Y da direção "de fora" do dock (será normalizado)
     * @param solidWidth       largura da fixture sólida — decidido por quem chama
     * @param solidHeight      altura da fixture sólida — decidido por quem chama
     * @param solidCategoryBit categoria da fixture sólida
     * @param solidMaskBit     máscara da fixture sólida
     * @param sensorWidth      largura da fixture sensora — decidido por quem chama
     *                         (precisa alcançar além da extremidade sólida pra
     *                         detecção funcionar antes das duas fixturas sólidas
     *                         se tocarem; quanto, é decisão de quem chama)
     * @param sensorHeight     altura da fixture sensora — decidido por quem chama
     * @param dockCategoryBit  categoria da fixture sensora
     * @param dockMaskBit      máscara da fixture sensora
     * @param edgeMarginPx     folga entre a extremidade da fixture sólida e o weld point
     */
    public static DockPlacement at(
        float offsetX,
        float offsetY,
        float orientationX,
        float orientationY,
        float solidWidth,
        float solidHeight,
        short solidCategoryBit,
        short solidMaskBit,
        float sensorWidth,
        float sensorHeight,
        short dockCategoryBit,
        short dockMaskBit,
        float edgeMarginPx
    ) {
        Vector2 orientation = new Vector2(orientationX, orientationY).nor();

        FixtureData solidFixData = new FixtureData(
            0, 0,
            offsetX, offsetY,
            0,
            solidWidth, solidHeight,
            solidCategoryBit, solidMaskBit,
            false, false
        );

        Vector2 weldPoint = DockWeldPointHelper.computeWeldPoint(solidFixData, orientation, edgeMarginPx);

        FixtureData sensorFixData = new FixtureData(
            0, 0,
            offsetX, offsetY,
            0,
            sensorWidth, sensorHeight,
            dockCategoryBit, dockMaskBit,
            false, true // isSensor
        );

        return new DockPlacement(solidFixData, sensorFixData, orientation, weldPoint);
    }

    // ============================================================
    // Variante com passagem interna de passageiro (pra VehicleDockDoorComponent)
    // ============================================================

    /// Resultado de placement pra um dock COM porta interna de passageiro
    public static final class WithDoor {
        public final DockPlacement placement;
        public final FixtureData passengerFixData;

        private WithDoor(DockPlacement placement, FixtureData passengerFixData) {
            this.placement = placement;
            this.passengerFixData = passengerFixData;
        }
    }

    /**
     * Mesmo cálculo de {@link #at} mais uma fixture de passagem interna, no
     * MESMO centro/orientação da fixture sólida (mesma posição — é uma parede
     * que ocupa o mesmo vão, só que colide com passageiro em vez de casco).
     * Dimensões da passagem também decididas por quem chama.
     *
     * @param passengerWidth        largura da fixture de passagem
     * @param passengerHeight       altura da fixture de passagem
     * @param passengerCategoryBit  categoria própria de casco pra essa fixture
     * @param passengerMaskBit      máscara — normalmente só VEHICLE_PASSENGER.bit()
     */
    public static WithDoor withPassengerDoor(
        float offsetX,
        float offsetY,
        float orientationX,
        float orientationY,
        float solidWidth,
        float solidHeight,
        short solidCategoryBit,
        short solidMaskBit,
        float sensorWidth,
        float sensorHeight,
        short dockCategoryBit,
        short dockMaskBit,
        float passengerWidth,
        float passengerHeight,
        short passengerCategoryBit,
        short passengerMaskBit,
        float edgeMarginPx
    ) {
        DockPlacement placement = at(
            offsetX, offsetY,
            orientationX, orientationY,
            solidWidth, solidHeight,
            solidCategoryBit, solidMaskBit,
            sensorWidth, sensorHeight,
            dockCategoryBit, dockMaskBit,
            edgeMarginPx
        );

        FixtureData passengerFixData = new FixtureData(
            0, 0,
            offsetX, offsetY,
            0,
            passengerWidth, passengerHeight,
            passengerCategoryBit, passengerMaskBit,
            false, false
        );

        return new WithDoor(placement, passengerFixData);
    }
}

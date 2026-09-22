package official.sketchbook.game.util.helper.body;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.helper.body.FixtureData;

import static official.sketchbook.PhysicsConfiguration.toMeters;

/**
 * Calcula o weld point de um dock: a extremidade da fixture FÍSICA (fixData,
 * não a sensor) na direção da orientação local do dock, mais uma folga opcional.
 * <p>
 * Extremidade = centro da fixture (offset + globalOffset) + meia dimensão
 * relevante na direção da orientação. "Meia dimensão relevante" é a projeção
 * de (width/2, height/2) sobre a orientação — funciona tanto pra orientações
 * puramente axiais (1,0)/(0,1)/etc quanto, de forma aproximada, pra diagonais.
 * <p>
 * Ponto fica ANEXADO à parte sólida, não à sensor — é isso que evita a fixture
 * de dock recém-soldada colidir imediatamente com a outra body.
 */
public final class DockWeldPointHelper {

    private DockWeldPointHelper() {
    }

    /**
     * @param solidFixData    a fixture FÍSICA do dock (não a trigger/sensor)
     * @param localOrientation direção "de fora" do dock, no espaço do body, unitária
     * @param edgeMarginPx    folga extra além da extremidade, em pixels (pode ser 0;
     *                        Thiago pediu pra testar 0 primeiro e só adicionar se
     *                        houver colisão espúria entre as duas fixtures soldadas)
     * @return o weld point em METROS, no espaço do body — pronto pra
     *         WeldJointDef.localAnchorA/B
     */
    public static Vector2 computeWeldPoint(
        FixtureData solidFixData,
        Vector2 localOrientation,
        float edgeMarginPx
    ) {
        float centerX = solidFixData.offsetX + solidFixData.globalOffsetX;
        float centerY = solidFixData.offsetY + solidFixData.globalOffsetY;

        float halfExtent =
            Math.abs(localOrientation.x) * (solidFixData.width / 2f) +
                Math.abs(localOrientation.y) * (solidFixData.height / 2f);

        float distancePx = halfExtent + edgeMarginPx;

        float edgeX = centerX + localOrientation.x * distancePx;
        float edgeY = centerY + localOrientation.y * distancePx;

        return new Vector2(toMeters(edgeX), toMeters(edgeY));
    }
}

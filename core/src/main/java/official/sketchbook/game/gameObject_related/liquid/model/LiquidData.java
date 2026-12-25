package official.sketchbook.game.gameObject_related.liquid.model;

import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import com.badlogic.gdx.graphics.Color;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;

public class LiquidData {
    public RoomObjectScope scope = RoomObjectScope.LOCAL;

    /// Nome do liquido
    public final String name;

    /// Id de referência
    public final int id;

    /// Valores de propriedade de liquido
    public final float
        density,        //Densidade do liquido, irá determinar o quão fácil ou difícil é para um objeto boiar
        drag;     //Resistencia de movimento, o quão difícil é para acelerar, e o quão fácil é para desacelerar

    /** Viscosidade relativa à água. Independente do arrasto aplicado ao corpo. */
    public static final float WATER_VISCOSITY = 1f;
    public final float viscosity;

    public static final float DEFAULT_PROPAGATION_SPEED = 180f;
    public final float propagationSpeed, waveDamping, waveImpactMultiplier;
    public final float bottomColor, surfaceColor;

    /** O RGB principal define a superfície. O gradiente define o fundo e as opacidades relativas. */
    public static final class Gradient implements EmbeddedSaveData {
        @SaveField(value = "same_color_gradient_shadow", required = false) public boolean sameColorGradientShadow;
        @SaveField(value = "gradient_shadow_scale", required = false) public float gradientShadowScale = 1f;
        @SaveField public int red;
        @SaveField public int green;
        @SaveField public int blue;
        @SaveField(value = "surface_opacity", required = false) public float surfaceOpacity = 1f;
        @SaveField(value = "bottom_opacity", required = false) public float bottomOpacity = 1f;
    }

    private static float checkedOpacity(float value, String name) {
        if (!Float.isFinite(value) || value < 0 || value > 1) {
            throw new LocalToPersistenceDataCoherenceException("Opacidade fora de [0, 1] em " + name);
        }
        return value;
    }

    private static float pack(int red, int green, int blue, float alpha, String name) {
        if (red < 0 || red > 255 || green < 0 || green > 255 || blue < 0 || blue > 255) {
            throw new LocalToPersistenceDataCoherenceException("RGB fora de [0, 255] em " + name);
        }
        return Color.toFloatBits(red, green, blue, Math.round(alpha * 255));
    }

    public LiquidData(String name, int id, float density, float drag) {
        this(name, id, density, drag, DEFAULT_PROPAGATION_SPEED, -1f);
    }

    public LiquidData(String name, int id, float density, float drag, float propagationSpeed, float waveDamping) {
        this(name, id, density, drag, propagationSpeed, waveDamping, 1f, 30, 128, 195);
    }

    public LiquidData(String name, int id, float density, float drag, float propagationSpeed, float waveDamping,
                      float waveImpactMultiplier, int red, int green, int blue) {
        this(name, id, density, drag, propagationSpeed, waveDamping, waveImpactMultiplier,
            red, green, blue, 1f, null);
    }

    public LiquidData(String name, int id, float density, float drag, float propagationSpeed, float waveDamping,
                      float waveImpactMultiplier, int red, int green, int blue, float opacity, Gradient gradient) {
        this(name, id, density, drag, propagationSpeed, waveDamping, waveImpactMultiplier,
            red, green, blue, opacity, gradient, WATER_VISCOSITY);
    }

    public LiquidData(String name, int id, float density, float drag, float propagationSpeed, float waveDamping,
                      float waveImpactMultiplier, int red, int green, int blue, float opacity, Gradient gradient,
                      float viscosity) {
        if (!Float.isFinite(viscosity) || viscosity <= 0)
            throw new LocalToPersistenceDataCoherenceException("Viscosidade inválida em " + name);
        this.viscosity = viscosity;
        if (!Float.isFinite(waveImpactMultiplier) || waveImpactMultiplier < 0) {
            throw new LocalToPersistenceDataCoherenceException("wave_impact_multiplier inválido em " + name);
        }
        this.waveImpactMultiplier = waveImpactMultiplier;
        checkedOpacity(opacity, name);
        if (gradient == null) {
            // Preserva os alfas dos saves antigos.
            bottomColor = pack(red, green, blue, opacity * (75f / 255f), name);
            surfaceColor = pack(red, green, blue, opacity * (120f / 255f), name);
        } else {
            boolean same = gradient.sameColorGradientShadow;
            float scale = checkedOpacity(gradient.gradientShadowScale, "gradient_shadow_scale");
            int r = same ? red : gradient.red;
            int g = same ? green : gradient.green;
            int b = same ? blue : gradient.blue;
            bottomColor = pack(Math.round(r * scale), Math.round(g * scale), Math.round(b * scale),
                opacity * checkedOpacity(gradient.bottomOpacity, name), name);
            surfaceColor = pack(red, green, blue, opacity * checkedOpacity(gradient.surfaceOpacity, name), name);
        }
        this.propagationSpeed = propagationSpeed;
        this.waveDamping = waveDamping < 0 ? Math.max(0.5f, drag) : waveDamping;
        this.name = name;
        this.id = id;
        this.density = density;
        this.drag = drag;
    }

    public LiquidData() {
        this("", -1, 0, 0);
    }

    @Override
    public String toString() {
        return "LiquidData{" +
            "name='" + name + '\'' +
            ", id=" + id +
            ", density=" + density +
            ", resistance=" + drag +
            '}';
    }
}

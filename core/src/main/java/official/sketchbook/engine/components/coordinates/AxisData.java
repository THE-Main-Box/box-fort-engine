package official.sketchbook.engine.components.coordinates;

public class AxisData {
    public float
        x,
        y,
        z;

    public AxisData(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public AxisData() {
        this(0, 0, 0);
    }
}

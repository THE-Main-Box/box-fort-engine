package official.sketchbook.engine.components.coordinates;

public class Transform {

    public AxisData
        pos,
        dimensions,
        rotation;

    public boolean
        mirrorX,
        mirrorY,
        mirrorZ;

    public Transform() {
        this(
            new AxisData(),
            new AxisData(),
            new AxisData(),
            false,
            false,
            false
        );
    }

    public Transform(
        AxisData pos,
        AxisData dimensions,
        AxisData rotation,
        boolean mirrorX,
        boolean mirrorY,
        boolean mirrorZ
    ) {
        this.pos = pos;
        this.dimensions = dimensions;
        this.rotation = rotation;
        this.mirrorX = mirrorX;
        this.mirrorY = mirrorY;
        this.mirrorZ = mirrorZ;
    }
}

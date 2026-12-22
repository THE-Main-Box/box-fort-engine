package official.sketchbook.game.screen_related.objectManagementSystem;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import official.sketchbook.PhysicsConfiguration;
import official.sketchbook.game.components_related.detection.SensorScan;
import official.sketchbook.game.components_related.inventory.InventoryComponent;
import official.sketchbook.game.items.Sensor;
import official.sketchbook.game.items.Sonar;

/** Draw after the world batch and before the user interface. */
public final class SensorRenderer implements Disposable {
    private final ShaderProgram shader = new ShaderProgram(
        Gdx.files.internal("shaders/sensor.vert"), Gdx.files.internal("shaders/sensor.frag"));
    private final Mesh fan;
    private SensorScan uploaded;
    private long revision;

    public SensorRenderer() {
        if (!shader.isCompiled()) throw new IllegalStateException(shader.getLog());
        fan = new Mesh(false, SensorScan.MAX_VERTICES, 0,
            new VertexAttribute(VertexAttributes.Usage.Position, 2, "a_position"));
    }

    public void draw(Batch batch, InventoryComponent inventory, Matrix4 camera) {
        var sensor = inventory.sensor();
        if (sensor == null || !sensor.visible() || sensor.profile().opacity == 0) return;
        batch.end();
        shader.bind();
        shader.setUniformMatrix("u_camera", camera);
        shader.setUniformf("u_ppm", PhysicsConfiguration.PPM);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        drawSensor(sensor);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        Gdx.gl.glDisable(GL20.GL_BLEND);
        batch.begin();
    }

    private void drawSensor(Sensor sensor) {
        var profile = sensor.profile();
        var scan = sensor.scan();
        var rgb = profile.effect;
        shader.setUniformf("u_color", rgb.red / 255f, rgb.green / 255f, rgb.blue / 255f, profile.opacity);
        shader.setUniformf("u_origin", scan.vertices[0], scan.vertices[1]);
        shader.setUniformf("u_range", profile.range);
        if (sensor instanceof Sonar pulse) {
            shader.setUniformf("u_wave", pulse.elapsed(), pulse.profile().speed, pulse.profile().reveal);
        } else {
            shader.setUniformf("u_direction", scan.directionX, scan.directionY, scan.edgeCos);
            shader.setUniformf("u_wave", -1, 1, 1);
        }
        if (uploaded != scan || revision != scan.revision()) {
            fan.setVertices(scan.vertices, 0, scan.count * 2);
            uploaded = scan;
            revision = scan.revision();
        }
        fan.render(shader, GL20.GL_TRIANGLE_FAN, 0, scan.count);
    }

    @Override public void dispose() {
        fan.dispose();
        shader.dispose();
    }
}

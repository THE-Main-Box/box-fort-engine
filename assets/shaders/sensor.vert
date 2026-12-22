attribute vec2 a_position;
uniform mat4 u_camera;
uniform float u_ppm;
uniform vec2 u_origin;
varying vec2 v_delta;

void main() {
    v_delta = a_position - u_origin;
    gl_Position = u_camera * vec4(a_position * u_ppm, 0.0, 1.0);
}

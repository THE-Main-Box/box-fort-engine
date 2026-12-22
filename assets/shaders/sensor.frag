#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_delta;
uniform vec4 u_color;
uniform float u_range;
uniform vec3 u_direction;
uniform vec3 u_wave;

void main() {
    float d = length(v_delta);
    float alpha;
    if (u_wave.x < 0.0) {
        float cosine = dot(v_delta / max(d, 0.0001), u_direction.xy);
        float edge = u_direction.z;
        float cone = edge < -0.999 ? 1.0 : smoothstep(edge, edge + max(0.0001, 0.42 * (1.0 - edge)), cosine);
        alpha = cone * (1.0 - smoothstep(0.0, 1.0, d / u_range));
    } else {
        float age = u_wave.x - d / u_wave.y;
        if (age < 0.0 || age >= u_wave.z) discard;
        float trail = 1.0 - smoothstep(0.0, u_wave.z, age);
        float front = 1.0 - smoothstep(0.0, min(0.055, u_wave.z), age);
        alpha = (0.72 * front + 0.28 * trail) * (1.0 - 0.35 * (d / u_range));
    }
    gl_FragColor = vec4(u_color.rgb, u_color.a * alpha);
}

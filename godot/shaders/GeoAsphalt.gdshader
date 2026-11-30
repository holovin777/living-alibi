shader_type spatial;
render_mode cull_disabled;
varying vec2 ground_position;
uniform float wetness : hint_range(0.0, 1.0) = 0.0;
uniform float rainfall : hint_range(0.0, 1.0) = 0.0;

void vertex() {
    ground_position = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xz;
}

float grain(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float value_noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(grain(i), grain(i+vec2(1.0,0.0)), f.x),
               mix(grain(i+vec2(0.0,1.0)), grain(i+vec2(1.0)), f.x), f.y);
}

void fragment() {
    vec2 p = ground_position;
    float footprint = length(fwidth(p));
    float coarse = value_noise(p * 1.8);
    float broad = value_noise(p * 0.19);
    float fine = grain(floor(p * 35.0));
    float grit = (1.0 - smoothstep(0.02, 0.12, footprint));
    float worn = smoothstep(0.57, 0.83, broad * 0.75 + coarse * 0.25);
    float patch = smoothstep(0.42, 0.48, value_noise(p * vec2(0.53, 0.39)));
    float variation = (coarse - 0.5) * 0.043 + (fine - 0.5) * 0.065 * grit;
    vec3 dry = vec3(0.31, 0.32, 0.33) + vec3(variation + worn * 0.045 - patch * 0.023);
    // Shallow damp areas have a separate roughness; no fake mirror reflections.
    float puddle = smoothstep(0.56, 0.80, value_noise(p * 0.45)) * wetness;
    ALBEDO = mix(dry, dry * vec3(0.63, 0.68, 0.72), wetness * 0.85 + puddle * 0.15);
    ROUGHNESS = mix(mix(0.92, 0.76, worn), 0.36, wetness);
    ROUGHNESS = mix(ROUGHNESS, 0.15, puddle);
    // Subtle expanding surface rings during rain, only on the dampest patches.
    vec2 cell = p * 3.0;
    float seed = grain(floor(cell));
    vec2 center = vec2(0.22+seed*0.56,0.22+grain(floor(cell)+vec2(4.0,7.0))*0.56);
    float phase = fract(TIME * 0.9 + seed);
    float radius = phase * 0.34;
    float distance_to_ring = abs(length(fract(cell)-center)-radius);
    float ring = (1.0-smoothstep(0.015,0.055,distance_to_ring))*(1.0-phase);
    float ripple = ring * puddle * rainfall * (1.0-smoothstep(0.025,0.10,footprint));
    ALBEDO += vec3(ripple*0.035);
    SPECULAR = mix(0.27, 0.58, wetness) + ripple*0.12;
}

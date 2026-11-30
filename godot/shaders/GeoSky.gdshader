shader_type sky;

// A directional sky with procedural cloud banks and a soft solar halo.
// All parameters are driven by the existing game clock and server weather.
uniform vec4 top_color : source_color = vec4(0.32,0.52,0.74,1.0);
uniform vec4 horizon_color : source_color = vec4(0.83,0.89,0.94,1.0);
uniform vec4 ground_color : source_color = vec4(0.52,0.54,0.45,1.0);
uniform float cloud_cover : hint_range(0.0,1.0) = 0.18;
uniform float daylight_amount : hint_range(0.0,1.0) = 1.0;
uniform float cloud_shift = 0.0;
uniform float sun_visibility : hint_range(0.0,1.0) = 1.0;

float cloud_hash(vec2 p) {
    return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);
}
float cloud_noise(vec2 p) {
    vec2 i=floor(p);
    vec2 f=fract(p);
    f=f*f*(3.0-2.0*f);
    return mix(mix(cloud_hash(i),cloud_hash(i+vec2(1.0,0.0)),f.x),
        mix(cloud_hash(i+vec2(0.0,1.0)),cloud_hash(i+vec2(1.0,1.0)),f.x),f.y);
}
void sky() {
    vec3 dir=normalize(EYEDIR);
    float elevation=dir.y;
    float gradient=pow(clamp(elevation,0.0,1.0),0.52);
    vec3 background=mix(horizon_color.rgb,top_color.rgb,gradient);
    if (elevation<0.0) {
        background=mix(horizon_color.rgb,ground_color.rgb,smoothstep(0.0,0.6,-elevation));
    }
    // Project the cloud plane above the observer; fade close to the horizon.
    vec2 p=dir.xz/max(elevation+0.22,0.22)*2.4+vec2(cloud_shift,cloud_shift*0.31);
    float field=cloud_noise(p)*0.58+cloud_noise(p*2.15+vec2(9.2,3.8))*0.27
        +cloud_noise(p*4.4+vec2(12.4,6.1))*0.15;
    float threshold=mix(0.77,0.25,cloud_cover);
    float clouds=smoothstep(threshold-0.09,threshold+0.12,field)*smoothstep(0.02,0.24,elevation);
    vec3 cloud_tint=mix(vec3(0.10,0.13,0.20),mix(vec3(0.88,0.91,0.93),vec3(0.43,0.47,0.52),cloud_cover),daylight_amount);
    cloud_tint*=mix(0.78,1.10,field);
    float sun_dot=LIGHT0_ENABLED ? max(dot(dir,LIGHT0_DIRECTION),0.0) : 0.0;
    float halo=pow(sun_dot,32.0)*sun_visibility*0.25;
    float disk=smoothstep(0.99986,0.99997,sun_dot)*sun_visibility;
    background+=vec3(1.0,0.76,0.48)*(halo+disk*0.85)*smoothstep(-0.02,0.03,elevation);
    COLOR=mix(background,cloud_tint,clouds*0.92);
}

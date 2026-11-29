shader_type spatial;
render_mode cull_disabled;
varying vec2 world_pos;
void vertex(){
    world_pos=(MODEL_MATRIX*vec4(VERTEX,1.0)).xz;
}
void fragment(){
    vec2 p=world_pos/0.14;
    p.x+=0.5*mod(floor(p.y),2.0);
    vec2 cell=floor(p);
    vec2 f=fract(p);
    float edge=min(min(f.x,1.0-f.x),min(f.y,1.0-f.y));
    float aa=max(0.035,length(fwidth(p))*0.5);
    float mortar=1.0-smoothstep(0.035,0.035+aa,edge);
    float noise=fract(sin(dot(cell,vec2(127.1,311.7)))*43758.5453);
    float detail=1.0-smoothstep(0.3,1.2,length(fwidth(p)));
    vec3 stone=mix(vec3(0.32,0.30,0.27),vec3(0.55,0.51,0.45),noise);
    ALBEDO=mix(vec3(0.42,0.39,0.35),mix(stone,vec3(0.24,0.23,0.21),mortar),detail);
    ROUGHNESS=0.94;
}

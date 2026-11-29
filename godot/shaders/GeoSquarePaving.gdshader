shader_type spatial;
render_mode cull_disabled;
uniform vec2 square_center=vec2(0.0);
uniform vec2 square_axis=vec2(1.0,0.0);
uniform float square_length=120.0;
uniform float square_width=36.0;
varying vec2 world_pos;
void vertex(){
    world_pos=(MODEL_MATRIX*vec4(VERTEX,1.0)).xz;
}
void fragment(){
    vec2 p=world_pos/0.075;
    p.x+=0.5*mod(floor(p.y),2.0);
    vec2 cell=floor(p);
    vec2 f=fract(p);
    float edge=min(min(f.x,1.0-f.x),min(f.y,1.0-f.y));
    float aa=max(0.035,length(fwidth(p))*0.5);
    float mortar=1.0-smoothstep(0.035,0.035+aa,edge);
    float noise=fract(sin(dot(cell,vec2(127.1,311.7)))*43758.5453);
    float detail=1.0-smoothstep(0.3,1.2,length(fwidth(p)));
    vec3 stone=mix(vec3(0.21,0.23,0.24),vec3(0.46,0.43,0.37),noise);
    ALBEDO=mix(vec3(0.42,0.39,0.35),mix(stone,vec3(0.24,0.23,0.21),mortar),detail);
    vec2 relative=world_pos-square_center;
    vec2 q=vec2(dot(relative,square_axis),dot(relative,vec2(-square_axis.y,square_axis.x)));
    float radius=square_width*0.33;
    float spacing=max(square_length/3.0,1.0);
    float cx=mod(q.x+spacing*0.5,spacing)-spacing*0.5;
    float ring=abs(length(vec2(cx,q.y))-radius);
    float inner=abs(length(vec2(cx,q.y))-radius*0.77);
    float line=min(abs(q.y),abs(abs(q.y)-square_width*0.43));
    float transverse=abs(abs(q.x)-square_length*0.44);
    float mark=min(min(ring,inner),min(line,transverse));
    float blend=1.0-smoothstep(0.18,0.28,mark);
    ALBEDO=mix(ALBEDO,vec3(0.65,0.59,0.47),blend*0.92);
    ROUGHNESS=0.94;
}

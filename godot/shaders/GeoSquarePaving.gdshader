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
    // Rounded, irregular stone setts instead of a flat rectangular tile grid.
    vec2 p=world_pos/vec2(0.082,0.105);
    p.x+=0.5*mod(floor(p.y),2.0);
    vec2 cell=floor(p);
    vec2 f=fract(p)-0.5;
    float noise=fract(sin(dot(cell,vec2(127.1,311.7)))*43758.5453);
    float noise2=fract(sin(dot(cell,vec2(269.5,183.3)))*43758.5453);
    f+=(vec2(noise,noise2)-0.5)*0.07;
    vec2 rounded=max(abs(f)-vec2(0.19,0.23),vec2(0.0));
    float edge=length(rounded)-(0.205+noise2*0.025);
    float aa=max(0.025,length(fwidth(p))*0.5);
    float rock=1.0-smoothstep(-aa,aa,edge);
    float detail=1.0-smoothstep(0.3,1.2,length(fwidth(p)));
    vec3 stone=mix(vec3(0.12,0.135,0.14),vec3(0.30,0.31,0.30),noise);
    float crown=1.0-smoothstep(-0.21,0.0,edge);
    stone*=0.86+0.19*crown;
    ALBEDO=mix(vec3(0.35,0.33,0.30),mix(vec3(0.20,0.19,0.18),stone,rock),detail);
    vec2 relative=world_pos-square_center;
    vec2 q=vec2(dot(relative,square_axis),dot(relative,vec2(-square_axis.y,square_axis.x)));
    float radius=square_width*0.33;
    float spacing=max(square_length/3.0,1.0);
    float cx=mod(q.x+spacing*0.5,spacing)-spacing*0.5;
    float ring=abs(length(vec2(cx,q.y))-radius);
    float inner=abs(length(vec2(cx,q.y))-radius*0.77);
    float line=min(abs(q.y),abs(abs(q.y)-square_width*0.43));
    float transverse=abs(abs(q.x)-square_length*0.44);
    float theta=atan(q.y,cx);
    float rosette=abs(length(vec2(cx,q.y))-radius*(0.54+0.18*cos(theta*8.0)));
    float mark=min(min(min(ring,inner),rosette),min(line,transverse));
    float blend=1.0-smoothstep(0.18,0.28,mark);
    // Preserve individual stone texture within the pale ornamental bands.
    vec3 pale=mix(vec3(0.55,0.54,0.50),vec3(0.83,0.82,0.77),noise);
    vec3 pale_setts=mix(vec3(0.61,0.56,0.48),mix(vec3(0.25,0.23,0.20),pale,rock),detail);
    ALBEDO=mix(ALBEDO,pale_setts,blend);
    ROUGHNESS=0.94;
}

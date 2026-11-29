extends Node3D
## Local vehicle presentation; authoritative condition and motion come from Java.
var lamps: Dictionary={}
var horn: AudioStreamPlayer3D
var smoke: CPUParticles3D
var last_condition: int=100
var flames: CPUParticles3D
var blast: CPUParticles3D
var fire_light: OmniLight3D
var observed_condition: int=-1
var blast_count: int=0
var flash_remaining: float=0.0
var damage_meshes: Dictionary={}
var tire_meshes: Array[MeshInstance3D]=[]

func configure(kind: String,player: bool=false) -> void:
    var heavy: bool=kind in ["BUS","TRUCK","FIRE"]
    var ambulance: bool=kind=="AMBULANCE"
    var length: float=3.58 if heavy else (2.38 if ambulance else 1.84)
    var width: float=1.05 if heavy else (0.85 if ambulance else 0.72)
    var height: float=0.92 if heavy or ambulance else 0.67
    if not player:
        for side in [-1,1]:
            var x: float=float(side)*width
            var suffix: String="L" if side<0 else "R"
            _lamp("front"+suffix,Vector3(x,height,-length),Color("#fff4cb"),Vector3(.23,.09,.05))
            _lamp("rear"+suffix,Vector3(x,height,length),Color("#f02922"),Vector3(.22,.10,.05))
            _lamp("reverse"+suffix,Vector3(x*.72,height+.10,length),Color("#f1f5ff"),Vector3(.12,.065,.05))
            _lamp("turn_front"+suffix,Vector3(x,height-.11,-length),Color("#ffac2b"),Vector3(.13,.07,.05))
            _lamp("turn_rear"+suffix,Vector3(x,height-.12,length),Color("#ffac2b"),Vector3(.13,.07,.05))
    if not player and kind=="CAR":_build_damage_proxies()
    if player:
        horn=AudioStreamPlayer3D.new()
        horn.max_distance=55.0
        horn.unit_size=6.0
        horn.volume_db=-8.0
        horn.stream=_horn_sound()
        add_child(horn)
    smoke=CPUParticles3D.new()
    smoke.position=Vector3(0,1.0,-length*.70)
    smoke.amount=18
    smoke.lifetime=1.6
    smoke.direction=Vector3.UP
    smoke.spread=25.0
    smoke.gravity=Vector3(0,.25,0)
    smoke.initial_velocity_min=.35
    smoke.initial_velocity_max=.8
    smoke.scale_amount_min=.6
    smoke.scale_amount_max=1.7
    var mesh:=SphereMesh.new()
    mesh.radius=.09
    mesh.height=.18
    mesh.radial_segments=6
    mesh.rings=3
    var mat:=StandardMaterial3D.new()
    mat.albedo_color=Color(.21,.22,.23,.55)
    mat.transparency=BaseMaterial3D.TRANSPARENCY_ALPHA
    mesh.material=mat
    smoke.mesh=mesh
    smoke.emitting=false
    add_child(smoke)
    # Separate visual state from Java's authoritative mechanical condition.
    flames=_hot_particles(Vector3(0,1.0,-length*.70),24,.7,false)
    blast=_hot_particles(Vector3(0,1.0,-length*.70),48,.65,true)
    fire_light=OmniLight3D.new()
    fire_light.position=flames.position
    fire_light.light_color=Color("#ff8a35")
    fire_light.omni_range=5.0
    fire_light.shadow_enabled=false
    fire_light.visible=false
    add_child(fire_light)

func _hot_particles(at: Vector3,count: int,lifetime_seconds: float,burst: bool) -> CPUParticles3D:
    var particles:=CPUParticles3D.new()
    particles.position=at
    particles.amount=count
    particles.lifetime=lifetime_seconds
    particles.one_shot=burst
    particles.explosiveness=1.0 if burst else 0.0
    particles.direction=Vector3.UP
    particles.spread=180.0 if burst else 26.0
    particles.gravity=Vector3(0,-2.0,0) if burst else Vector3(0,.8,0)
    particles.initial_velocity_min=2.0 if burst else .7
    particles.initial_velocity_max=6.0 if burst else 1.7
    particles.scale_amount_min=.5
    particles.scale_amount_max=1.6
    var shape:=SphereMesh.new()
    shape.radius=.17 if burst else .10
    shape.height=shape.radius*2.0
    shape.radial_segments=6
    shape.rings=3
    var material:=StandardMaterial3D.new()
    material.albedo_color=Color("#ff9c36")
    material.emission_enabled=true
    material.emission=Color("#ff5920")
    material.emission_energy_multiplier=2.2
    shape.material=material
    particles.mesh=shape
    particles.emitting=false
    add_child(particles)
    return particles

func _process(delta: float) -> void:
    if not is_instance_valid(fire_light):return
    flash_remaining=maxf(0.0,flash_remaining-delta)
    var burning: bool=flames.emitting
    fire_light.visible=burning or flash_remaining>0.0
    fire_light.light_energy=(1.25+.35*sin(Time.get_ticks_msec()*.024) if burning else 0.0)+flash_remaining*12.0

func update_fire(condition: int,active: bool) -> void:
    if not is_instance_valid(flames):return
    if not active:
        flames.emitting=false
        blast.emitting=false
        flash_remaining=0.0
        fire_light.visible=false
        observed_condition=-1
        return
    flames.emitting=condition<=10
    # An already wrecked car entering view must not explode again.
    if observed_condition>0 and condition<=0:
        blast.restart()
        blast.emitting=true
        flash_remaining=.55
        blast_count+=1
    elif condition>10:
        blast.emitting=false
        flash_remaining=0.0
    observed_condition=condition
    fire_light.visible=flames.emitting or flash_remaining>0.0

func _lamp(id: String,at: Vector3,color: Color,size: Vector3) -> void:
    var part:=MeshInstance3D.new()
    var mesh:=BoxMesh.new()
    mesh.size=size
    part.mesh=mesh
    var mat:=StandardMaterial3D.new()
    mat.albedo_color=color.darkened(.65)
    mat.emission_enabled=true
    mat.emission=color
    mat.emission_energy_multiplier=0.0
    part.material_override=mat
    part.position=at
    add_child(part)
    lamps[id]=mat

func _glow(id: String,energy: float) -> void:
    if not lamps.has(id):return
    var mat: StandardMaterial3D=lamps[id]
    mat.emission_energy_multiplier=energy

func update_effects(lights: bool,braking: bool,reversing: bool,indicator: int,condition: int,active: bool=true) -> void:
    var blink: bool=int(Time.get_ticks_msec()/400.0)%2==0
    for suffix in ["L","R"]:
        _glow("front"+suffix,1.8 if active and lights else 0.0)
        _glow("rear"+suffix,2.8 if active and braking else (0.65 if active and lights else 0.0))
        _glow("reverse"+suffix,2.0 if active and reversing else 0.0)
        var turn: bool=active and blink and (indicator==2 or indicator==(-1 if suffix=="L" else 1))
        _glow("turn_front"+suffix,2.5 if turn else 0.0)
        _glow("turn_rear"+suffix,2.5 if turn else 0.0)
    if is_instance_valid(smoke):smoke.emitting=active and condition<35
    update_fire(condition,active)
    last_condition=condition

func _damage_patch(at: Vector3,size: Vector3,angle: float) -> MeshInstance3D:
    var part:=MeshInstance3D.new()
    var mesh:=BoxMesh.new()
    mesh.size=size
    part.mesh=mesh
    var mat:=StandardMaterial3D.new()
    mat.albedo_color=Color("#55575a")
    mat.roughness=.92
    part.material_override=mat
    part.position=at
    part.rotation.y=angle
    add_child(part)
    part.hide()
    return part

func _build_damage_proxies() -> void:
    damage_meshes["front"]=_damage_patch(Vector3(0,.58,-1.81),Vector3(1.15,.18,.08),.08)
    damage_meshes["rear"]=_damage_patch(Vector3(0,.59,1.81),Vector3(1.15,.18,.08),-.08)
    damage_meshes["left"]=_damage_patch(Vector3(-.91,.66,.1),Vector3(.04,.24,.82),.04)
    damage_meshes["right"]=_damage_patch(Vector3(.91,.66,.1),Vector3(.04,.24,.82),-.04)
    for z in [-1.16,1.16]:
        for x in [-.85,.85]:
            var tire:=_damage_patch(Vector3(x,.13,z),Vector3(.20,.12,.48),0.0)
            tire.material_override.albedo_color=Color("#242424")
            tire_meshes.append(tire)

func update_parts(parts: Dictionary) -> void:
    for name in damage_meshes:
        var patch: MeshInstance3D=damage_meshes[name]
        var damage: float=clampf(float(parts.get(name,0))/100.0,0.0,1.0)
        patch.visible=damage>0.05
        patch.scale.y=.5+damage
    var mask: int=int(parts.get("tires",0))
    for i in range(tire_meshes.size()):
        tire_meshes[i].visible=(mask & (1<<i))!=0

func honk() -> void:
    if is_instance_valid(horn) and not horn.playing:horn.play()

static func _horn_sound() -> AudioStreamWAV:
    var rate: int=16000
    var frames: int=5600
    var bytes:=PackedByteArray()
    bytes.resize(frames*2)
    for i in range(frames):
        var t: float=float(i)/rate
        var envelope: float=minf(1.0,minf(t,.35-t)/.025)
        var tone: float=(sin(TAU*440.0*t)+.7*sin(TAU*554.0*t)+.2*sin(TAU*880.0*t))*.25
        bytes.encode_s16(i*2,int(tone*maxf(0.0,envelope)*32767.0))
    var stream:=AudioStreamWAV.new()
    stream.format=AudioStreamWAV.FORMAT_16_BITS
    stream.mix_rate=rate
    stream.data=bytes
    return stream

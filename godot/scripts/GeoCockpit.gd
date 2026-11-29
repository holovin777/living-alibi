extends Node3D
## Lightweight first-person cabin, independent of authoritative road simulation.
var steering: Node3D
var speed_display: Label3D
var gear_display: Label3D
var signal_display: Label3D
var windshield_cracks: MeshInstance3D
var tire_display: Label3D
var driver_door: Node3D
var door_angle: float=0.0
var materials: Dictionary={}

func _box(at: Vector3,size: Vector3,color: Color) -> MeshInstance3D:
    var mesh:=BoxMesh.new()
    mesh.size=size
    var part:=MeshInstance3D.new()
    part.mesh=mesh
    if not materials.has(color):
        var mat:=StandardMaterial3D.new()
        mat.albedo_color=color
        mat.roughness=0.76
        materials[color]=mat
    part.material_override=materials[color]
    part.position=at
    add_child(part)
    return part

func _ready() -> void:
    var dark:=Color("#282e32")
    var trim:=Color("#4b555a")
    _box(Vector3(0,0.77,-0.65),Vector3(1.68,0.23,0.50),dark)
    _box(Vector3(0,0.56,-1.25),Vector3(1.70,0.12,0.95),Color("#55585a"))
    _box(Vector3(0,1.65,0.12),Vector3(1.67,0.08,1.48),trim)
    for side in [-1.0,1.0]:
        var x: float=float(side)*0.78
        var pillar:=_box(Vector3(x,1.23,-0.66),Vector3(0.095,0.84,0.12),trim)
        pillar.rotation.x=-0.24
        var panel:=_box(Vector3(x,0.79,0.06),Vector3(0.14,0.44,1.37),dark)
        var mirror:=_box(Vector3(x*1.23,1.10,-0.43),Vector3(0.26,0.14,0.16),dark)
        var mirror_glass:=_box(Vector3(x*1.23,1.10,-0.34),Vector3(0.21,0.10,0.018),Color("#81949f"))
        if side<0:
            driver_door=Node3D.new()
            driver_door.name="DriverDoor"
            driver_door.position=Vector3(x,.79,-.625)
            add_child(driver_door)
            panel.reparent(driver_door,true)
            mirror.reparent(driver_door,true)
            mirror_glass.reparent(driver_door,true)
    _box(Vector3(-0.33,0.95,-0.58),Vector3(0.43,0.16,0.10),Color("#151e22"))
    speed_display=Label3D.new()
    speed_display.name="SpeedDisplay"
    speed_display.position=Vector3(-0.33,0.96,-0.52)
    speed_display.font_size=42
    speed_display.pixel_size=0.0018
    speed_display.modulate=Color("#b6e7cf")
    speed_display.outline_size=0
    speed_display.no_depth_test=false
    add_child(speed_display)
    _box(Vector3(0.19,0.93,-0.55),Vector3(0.28,0.16,0.08),Color("#26363a"))
    gear_display=Label3D.new()
    gear_display.position=Vector3(0.19,0.94,-0.50)
    gear_display.pixel_size=0.0015
    gear_display.font_size=36
    gear_display.modulate=Color("#b6e7cf")
    gear_display.outline_size=0
    add_child(gear_display)
    for y in [0.80,0.84]:
        _box(Vector3(0.19,float(y),-0.39),Vector3(0.24,0.018,0.03),trim)
    _box(Vector3(0.13,0.43,0.04),Vector3(0.25,0.30,0.58),trim)
    steering=Node3D.new()
    steering.name="SteeringWheel"
    steering.position=Vector3(-0.33,0.97,-0.29)
    add_child(steering)
    var ring:=TorusMesh.new()
    ring.inner_radius=0.145
    ring.outer_radius=0.18
    var wheel:=MeshInstance3D.new()
    wheel.mesh=ring
    wheel.material_override=materials[dark]
    wheel.rotation.x=PI/2.0
    steering.add_child(wheel)
    var spoke:=_box(Vector3.ZERO,Vector3(0.31,0.045,0.035),dark)
    spoke.reparent(steering,false)
    var hub:=_box(Vector3.ZERO,Vector3(0.12,0.085,0.055),trim)
    hub.reparent(steering,false)
    signal_display=Label3D.new()
    signal_display.position=Vector3(-0.33,1.055,-0.52)
    signal_display.font_size=26
    signal_display.pixel_size=0.0015
    signal_display.outline_size=0
    signal_display.modulate=Color("#b6e7cf")
    add_child(signal_display)
    tire_display=Label3D.new()
    tire_display.position=Vector3(0.19,1.045,-0.50)
    tire_display.font_size=26
    tire_display.pixel_size=0.0015
    tire_display.modulate=Color("#f5b04c")
    add_child(tire_display)
    _build_cracks()
    update_instruments(0,0,1)
    update_signals(false,0,100)

func update_door(open: float,delta: float) -> void:
    if not is_instance_valid(driver_door):return
    door_angle=move_toward(door_angle,clampf(open,0.0,1.0)*-1.05,delta*3.5)
    driver_door.rotation.y=door_angle

func update_instruments(speed_kmh: float,turn: float,delta: float) -> void:
    if not is_instance_valid(steering):return
    steering.rotation.z=lerpf(steering.rotation.z,-turn*0.75,minf(delta*8.0,1.0))
    speed_display.text="%02d km/h" % roundi(absf(speed_kmh))
    gear_display.text="R" if speed_kmh<-0.1 else ("N" if absf(speed_kmh)<0.1 else "D%d" % gear_for_speed(speed_kmh))

func _build_cracks() -> void:
    windshield_cracks=MeshInstance3D.new()
    windshield_cracks.name="WindshieldCracks"
    var mesh:=ImmediateMesh.new()
    var material:=StandardMaterial3D.new()
    material.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
    material.albedo_color=Color(.83,.91,.94,.7)
    material.transparency=BaseMaterial3D.TRANSPARENCY_ALPHA
    mesh.surface_begin(Mesh.PRIMITIVE_LINES,material)
    var center:=Vector3(.46,1.21,-.77)
    var ends: Array[Vector3]=[Vector3(.73,1.56,-.66),Vector3(.04,1.53,-.67),Vector3(-.12,1.24,-.76),Vector3(.31,.99,-.83),Vector3(.73,1.02,-.83),Vector3(.76,1.30,-.74)]
    for i in range(ends.size()):
        var tip: Vector3=ends[i]
        var middle:=center.lerp(tip,.48)+Vector3(.025 if i%2==0 else -.025,.015,0)
        mesh.surface_add_vertex(center)
        mesh.surface_add_vertex(middle)
        mesh.surface_add_vertex(middle)
        mesh.surface_add_vertex(tip)
        var next: Vector3=ends[(i+1)%ends.size()]
        mesh.surface_add_vertex(center.lerp(tip,.28))
        mesh.surface_add_vertex(center.lerp(next,.31))
    mesh.surface_end()
    windshield_cracks.mesh=mesh
    add_child(windshield_cracks)
    windshield_cracks.hide()

func update_signals(lights: bool,indicator: int,condition: int) -> void:
    if not is_instance_valid(signal_display):return
    if is_instance_valid(windshield_cracks):windshield_cracks.visible=condition<35
    var blink: bool=int(Time.get_ticks_msec()/400.0)%2==0
    var indicators: String=("←" if indicator==-1 or indicator==2 else "")+(" →" if indicator==1 or indicator==2 else "")
    signal_display.text=(indicators if blink else "")+("  LIGHT" if lights else "")+("  ENGINE!" if condition<35 else "")
    signal_display.modulate=Color("#f5b04c") if condition<35 else Color("#b6e7cf")

func update_parts(parts: Dictionary) -> void:
    if not is_instance_valid(tire_display):return
    var mask: int=int(parts.get("tires",0))
    var labels: PackedStringArray=[]
    for i in range(4):
        if (mask & (1<<i))!=0:labels.append(["FL","FR","RL","RR"][i])
    tire_display.text="TYRE "+"/".join(labels) if not labels.is_empty() else ""
    if int(parts.get("glass",0))>0:windshield_cracks.show()

static func gear_for_speed(speed_kmh: float) -> int:
    return 1 if speed_kmh<15 else (2 if speed_kmh<30 else (3 if speed_kmh<48 else (4 if speed_kmh<65 else 5)))

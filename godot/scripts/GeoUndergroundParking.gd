extends Node3D
## B1 geometry. Coordinates match GeoResidentialParking's physical footprint.
const VehicleModels=preload("res://scripts/VehicleModels.gd")
const Sedan=preload("res://assets/vehicles/sedan.glb")
const DEPTH:=3.2
const RAMP_START:=5.0
const RAMP_END:=-11.0
const HALF_RAMP:=5.5
const HALF_ROOM:=9.0
const BACK:=-29.0
var gate: Node3D
var gate_collider: CollisionShape3D
var gate_progress:=0.0
var gate_permitted:=false
var occupancy: Label3D
var slot_label: Label3D
var bays: Array[Label3D]=[]
var parked: Dictionary={}
var mat_cache: Dictionary={}
var lamp_mat: StandardMaterial3D

static func floor_height(local: Vector2) -> float:
    if absf(local.x)<HALF_RAMP and local.y>=RAMP_END and local.y<RAMP_START:
        return -DEPTH*(RAMP_START-local.y)/(RAMP_START-RAMP_END)
    if absf(local.x)<HALF_ROOM and local.y>=BACK and local.y<RAMP_END:
        return -DEPTH
    return 0.0

func _material(color: Color) -> StandardMaterial3D:
    if not mat_cache.has(color):
        var mat:=StandardMaterial3D.new()
        mat.albedo_color=color
        mat.roughness=.83
        mat_cache[color]=mat
    return mat_cache[color]

func _box(at: Vector3,size: Vector3,color: Color,solid: bool=false,parent: Node3D=null) -> Node3D:
    var pivot:=Node3D.new()
    pivot.position=at
    (self if parent==null else parent).add_child(pivot)
    var mesh:=BoxMesh.new()
    mesh.size=size
    var visual:=MeshInstance3D.new()
    visual.mesh=mesh
    visual.material_override=_material(color)
    pivot.add_child(visual)
    if solid:
        var body:=StaticBody3D.new()
        var shape:=BoxShape3D.new()
        shape.size=size
        var collider:=CollisionShape3D.new()
        collider.shape=shape
        body.add_child(collider)
        pivot.add_child(body)
    return pivot

func _label(at: Vector3,words: String,size: float=.006,color: Color=Color.WHITE,yaw: float=0.0) -> Label3D:
    var label:=Label3D.new()
    label.text=words
    label.font_size=40
    label.pixel_size=size
    label.modulate=color
    label.rotation.y=yaw
    label.position=at
    add_child(label)
    return label

func _lamp(at: Vector3) -> void:
    var lamp:=_box(at,Vector3(1.65,.10,.24),Color.WHITE)
    if lamp_mat==null:
        lamp_mat=StandardMaterial3D.new()
        lamp_mat.albedo_color=Color("#eaf4ff")
        lamp_mat.emission_enabled=true
        lamp_mat.emission=Color("#eaf4ff")
        lamp_mat.emission_energy_multiplier=1.6
    (lamp.get_child(0) as MeshInstance3D).material_override=lamp_mat
    var light:=OmniLight3D.new()
    light.position=at-Vector3(0,.22,0)
    light.light_color=Color("#e5edff")
    light.light_energy=1.25
    light.omni_range=7.0
    add_child(light)

func build() -> void:
    var concrete:=Color("#959b9c")
    var dark:=Color("#44494d")
    var white:=Color("#f1f0df")
    var yellow:=Color("#e3b52f")
    var green:=Color("#227953")
    var rise:=DEPTH
    var run:=RAMP_START-RAMP_END
    var angle:=atan2(rise,run)
    var length:=sqrt(run*run+rise*rise)
    var ramp:=_box(Vector3(0,-rise*.5-.10*cos(angle),-3+.10*sin(angle)),Vector3(11,.20,length),dark,true)
    ramp.rotation.x=-angle
    for side in [-1.0,1.0]:
        var x:=float(side)
        # retaining walls extend above the street to protect the opening
        _box(Vector3(x*5.5,-1.0,-3),Vector3(.25,4.6,16),concrete,true)
        var curb:=_box(Vector3(x*3.65,-rise*.5+.09,-3),Vector3(.15,.16,length),yellow,true)
        curb.rotation.x=-angle
        var stripe:=_box(Vector3(x*4.65,-rise*.5+.015,-3),Vector3(.12,.025,length),white)
        stripe.rotation.x=-angle
        _label(Vector3(x*4.55,.65,5.25),"USCITA PEDONALE",.0035,Color("#55dd99"))
    # Underground room and roof. The surface remains at grade above the roof.
    _box(Vector3(0,-3.35,-20),Vector3(18,.30,18),dark,true)
    _box(Vector3(0,-.17,-20),Vector3(18,.34,18),concrete,true)
    for x in [-9.0,9.0]:
        _box(Vector3(x,-1.65,-20),Vector3(.25,3.1,18),concrete,true)
        _box(Vector3(x,-2.30,-20),Vector3(.26,.26,18),yellow)
        # Low surface boundary keeps cars from entering the roof footprint.
        _box(Vector3(x,.48,-20),Vector3(.25,.96,18),concrete,true)
    _box(Vector3(0,-1.65,-29),Vector3(18,3.1,.25),concrete,true)
    _box(Vector3(0,.48,-29),Vector3(18,.96,.25),concrete,true)
    for x in [-7.25,7.25]:
        _box(Vector3(x,-1.65,-11),Vector3(3.5,3.1,.25),concrete,true)
    # Fence across the front of the roof: above the ramp only, not across B1.
    _box(Vector3(0,.48,-11),Vector3(18,.96,.25),concrete,true)
    for x in [-3.45,3.45]:
        for z in [-13.0,-26.5]:
            _box(Vector3(x,-1.68,z),Vector3(.52,3.02,.52),concrete,true)
            _box(Vector3(x,-2.75,z),Vector3(.55,.65,.55),yellow)
    for row in range(3):
        var z: float=-16.0-float(row)*3.2
        for side in [-1.0,1.0]:
            var x: float=float(side)
            var index:=row+(0 if x<0 else 3)
            _box(Vector3(x*6.15,-3.185,z+1.6),Vector3(5.5,.025,.085),white)
            _box(Vector3(x*6.15,-3.185,z-1.6),Vector3(5.5,.025,.085),white)
            _box(Vector3(x*8.15,-3.10,z),Vector3(.15,.20,1.8),yellow,true)
            var label:=_label(Vector3(x*8.7,-1.8,z),str(index+1),.012,white,-PI/2 if x>0 else PI/2)
            # label array is indexed by slot, not build order
            label.set_meta("slot",index+1)
            bays.append(label)
    for z in [-13.8,-19.8,-25.5]:
        _lamp(Vector3(0,-.45,z))
        _lamp(Vector3(-6.3,-.45,z))
        _lamp(Vector3(6.3,-.45,z))
    for z in [-15.0,-20.0,-25.0]:
        _box(Vector3(0,-3.18,z),Vector3(.10,.025,1.6),white)
    _label(Vector3(0,-.62,-28.75),"B1  •  PARCHEGGIO",.011)
    _label(Vector3(4.5,-.58,-11.2),"USCITA ↑",.006,Color("#50e6a1"),PI)
    _label(Vector3(-4.5,-.58,-11.2),"USCITA ↑",.006,Color("#50e6a1"),PI)
    _box(Vector3(0,2.4,5.0),Vector3(7.5,.35,.3),concrete)
    for x in [-3.65,3.65]:
        _box(Vector3(x,1.15,5.0),Vector3(.22,2.3,.25),concrete,true)
    occupancy=_label(Vector3(0,2.43,5.19),"P  •  B1",.008)
    slot_label=_label(Vector3(-4.7,1.2,5.25),"",.004,Color("#f1e2aa"))
    # Barrier swings above the lane; keep a collision proxy until fully open.
    var gate_y:=floor_height(Vector2(0,3.0))
    gate=Node3D.new()
    gate.position=Vector3(-3.55,gate_y+.85,3.0)
    add_child(gate)
    _box(Vector3(3.55,0,0),Vector3(7.1,.12,.12),white,false,gate)
    for i in range(7):
        _box(Vector3(float(i)+.5,0,.071),Vector3(.42,.12,.025),Color("#bd3333"),false,gate)
    _box(Vector3(-3.55,gate_y+.42,3),Vector3(.30,.84,.35),Color("#476779"),true)
    var gate_body:=StaticBody3D.new()
    gate_body.position=Vector3(0,gate_y+.85,3)
    gate_collider=CollisionShape3D.new()
    var barrier:=BoxShape3D.new()
    barrier.size=Vector3(7.1,1.65,.14)
    gate_collider.shape=barrier
    gate_body.add_child(gate_collider)
    add_child(gate_body)

func update_record(record: Dictionary) -> void:
    gate_permitted=bool(record.get("gatePermit",false))
    occupancy.text="P  •  B1  •  %s/%s" % [record.get("occupied",0),record.get("capacity",6)]
    var mine:=int(record.get("mySlot",0))
    slot_label.text="POSTO %s · %s g" % [mine,record.get("daysLeft",0)] if mine>0 else "F · AFFITTA"
    var slots: Array=record.get("npcSlots",[])
    for label in bays:
        var index:=int(label.get_meta("slot"))
        label.modulate=Color("#52e4a0") if index==mine else (Color("#ef7973") if index in slots else Color.WHITE)
    _sync_npc_cars(record.get("parkedNpcSlots",[]))

func _sync_npc_cars(slots: Array) -> void:
    for id in parked.keys():
        if id not in slots:
            var old: Node3D=parked[id]
            remove_child(old)
            old.queue_free()
            parked.erase(id)
    for raw in slots:
        var index:=int(raw)
        if index<1 or index>6 or parked.has(index):continue
        var row: int=(index-1)%3
        var car:=Node3D.new()
        car.position=Vector3(-6.0 if index<=3 else 6.0,-3.15,-16.0-float(row)*3.2)
        car.rotation.y=PI/2 if index<=3 else -PI/2
        add_child(car)
        var colors: Array[Color]=[Color("#4d657b"),Color("#c7c7c3"),Color("#723934")]
        car.add_child(VehicleModels.build(0,Sedan,colors[row]))
        var body:=StaticBody3D.new()
        var collider:=CollisionShape3D.new()
        var shape:=BoxShape3D.new()
        shape.size=Vector3(1.84,1.4,4.0)
        collider.shape=shape
        collider.position.y=.7
        body.add_child(collider)
        car.add_child(body)
        parked[index]=car

func animate_gate(delta: float,viewer: Vector3,driving: bool) -> void:
    var local:=to_local(viewer)
    var near:=absf(local.x)<5 and absf(local.z-3)<7
    var inside:=local.z<3 and local.z>BACK and absf(local.x)<HALF_ROOM and local.y<.85
    var open_gate: bool=(gate_permitted and driving and near) or (inside and driving and near)
    gate_progress=move_toward(gate_progress,1.0 if open_gate else 0.0,delta*2.0)
    gate.rotation.z=gate_progress*PI*.5
    var passable: bool=open_gate and gate_progress>=.99
    if gate_collider.disabled!=passable:gate_collider.set_deferred("disabled",passable)

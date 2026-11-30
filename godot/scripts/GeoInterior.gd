extends Node3D
## Modular fictional interiors, streamed separately from the OSM exterior.
const LEVEL=150.0
const Lang=preload("res://scripts/GeoLanguage.gd")
var water_label: Label3D
const TAP_POSITION=Vector2(2.2,-6.1)
const TAP_REACH=1.9
var kitchen_tap: Node3D
var tap_stream: MeshInstance3D
var shower_stream: CPUParticles3D
var tv_screen: MeshInstance3D
var appliance_timer: float=0.0
var fridge_door: Node3D
var fridge_open: bool=false
var stove_glow: MeshInstance3D
var washer_drum: Node3D
var cooking_timer: float=0.0
var laundry_timer: float=0.0
var home_lights: Array[OmniLight3D]=[]
var lights_on: bool=true
var switch_indicator: MeshInstance3D

func set_home_lights(on: bool) -> void:
    lights_on=on
    for light in home_lights:
        light.visible=on
    if is_instance_valid(switch_indicator):
        switch_indicator.material_override=_mat(Color("#8de5a7") if on else Color("#555c60"))

func toggle_home_lights() -> void:
    set_home_lights(not lights_on)

func set_fridge_open(open: bool) -> void:
    fridge_open=open

func _fixture_mesh(parent: Node3D,at: Vector3,dimensions: Vector3,color: Color) -> MeshInstance3D:
    var node:=MeshInstance3D.new()
    var mesh:=BoxMesh.new()
    mesh.size=dimensions
    node.mesh=mesh
    node.material_override=_mat(color)
    node.position=at
    parent.add_child(node)
    return node
const HOME_POINTS={
    "tap":Vector2(2.2,-4.9), "meal":Vector2(4.4,-4.9),
    "fridge":Vector2(6.0,-4.6), "rest":Vector2(-3.35,-5.2),
    "tv":Vector2(-4.5,3.4), "shower":Vector2(5.5,4.65),
    "toilet":Vector2(5.6,3.5), "laundry":Vector2(1.45,4.5),
    "wash":Vector2(2.2,5.15), "clean":Vector2(-1.8,0.8),
    "light":Vector2(-1.65,6.05), "seat":Vector2(-4.45,5.45), "chair":Vector2(-1.45,4.45)
}
static func action_fixture(id: String) -> String:
    match id:
        "rebirth-home-tap":return "tap"
        "rebirth-home-meal","rebirth-home-microwave":return "meal"
        "rebirth-home-drink","local-grocery-unload":return "fridge"
        "rebirth-home-rest":return "rest"
        "rebirth-home-tv":return "tv"
        "rebirth-home-shower":return "shower"
        "rebirth-home-toilet":return "toilet"
        "rebirth-home-wash":return "wash"
        "rebirth-home-clean":return "clean"
        "rebirth-home-laundry","rebirth-home-buy-washer","rebirth-home-furnish-laundry":return "laundry"
        "rebirth-home-exit":return "exit"
    if id.begins_with("local-grocery-cook-"):return "meal"
    if id.begins_with("local-grocery-store-") or id.begins_with("local-grocery-pack-"):return "fridge"
    return ""

static func home_fixture(local: Vector2) -> String:
    var selected: String=""
    var nearest: float=1.25
    for id in HOME_POINTS:
        var distance: float=local.distance_to(HOME_POINTS[id])
        if distance<nearest:
            nearest=distance
            selected=id
    return selected

func animate_home_action(id: String) -> void:
    if not is_instance_valid(kitchen_tap):return
    if id=="tap":
        tap_stream.show()
        appliance_timer=3.0
    elif id=="shower":
        shower_stream.emitting=true
        appliance_timer=5.0
    elif id=="tv":
        tv_screen.show()
        appliance_timer=8.0
    elif id in ["meal","microwave"] or id.begins_with("local-grocery-cook-"):
        stove_glow.show()
        cooking_timer=6.0
    elif id=="laundry":
        laundry_timer=8.0

func _process(delta: float) -> void:
    if is_instance_valid(water_label):water_label.text=Lang.choose("WATER","ACQUA")
    if is_instance_valid(fridge_door):
        fridge_door.rotation.y=move_toward(fridge_door.rotation.y,1.45 if fridge_open else 0.0,delta*3.0)
    if cooking_timer>0.0:
        cooking_timer=maxf(0.0,cooking_timer-delta)
        if cooking_timer<=0.0:stove_glow.hide()
    if laundry_timer>0.0:
        laundry_timer=maxf(0.0,laundry_timer-delta)
        washer_drum.rotation.x+=delta*8.0
    if appliance_timer<=0.0:return
    appliance_timer=maxf(0.0,appliance_timer-delta)
    if appliance_timer<=0.0:
        if is_instance_valid(tap_stream):tap_stream.hide()
        if is_instance_valid(shower_stream):shower_stream.emitting=false
        if is_instance_valid(tv_screen):tv_screen.hide()

static func near_tap(local: Vector2) -> bool:
    return local.distance_to(TAP_POSITION)<=TAP_REACH
var materials: Dictionary={}
var task_board: Label3D
var task_board_text:=""
var fire_board: Label3D
var workshop_nodes: Dictionary={}
var workshop_labels: Array[Label3D]=[]

func _mat(color: Color) -> StandardMaterial3D:
    if not materials.has(color):
        var mat:=StandardMaterial3D.new()
        mat.albedo_color=color
        mat.roughness=0.88
        materials[color]=mat
    return materials[color]

func _box(at: Vector3,dimensions: Vector3,color: Color,solid: bool=true) -> void:
    var mesh:=BoxMesh.new()
    mesh.size=dimensions
    var visual:=MeshInstance3D.new()
    visual.mesh=mesh
    visual.material_override=_mat(color)
    visual.position=at
    add_child(visual)
    if solid:
        var body:=StaticBody3D.new()
        var shape:=CollisionShape3D.new()
        var bounds:=BoxShape3D.new()
        bounds.size=dimensions
        shape.shape=bounds
        body.position=at
        body.add_child(shape)
        add_child(body)

func _sign(words: String,at: Vector3) -> void:
    var sign_label:=Label3D.new()
    sign_label.text=words
    sign_label.font_size=48
    sign_label.pixel_size=0.012
    sign_label.position=at
    sign_label.modulate=Color("#f5e2bf")
    add_child(sign_label)

const FamilyScenery=preload("res://scripts/GeoFamilyScenery.gd")
var family_decor: Node3D
var family_decor_key: String=""

func sync_family_decor(scene: Dictionary) -> void:
    var key: String="%s:%s:%s:%s" % [scene.get("careHome",false),scene.get("children",0),scene.get("holiday",""),scene.get("birthday",false)]
    if key==family_decor_key:return
    family_decor_key=key
    if is_instance_valid(family_decor):
        remove_child(family_decor)
        family_decor.queue_free()
    family_decor=Node3D.new()
    family_decor.name="FamilyDecor"
    add_child(family_decor)
    FamilyScenery.interior(family_decor,scene)

func build(record: Dictionary) -> void:
    position=Vector3(float(record["x"]),LEVEL,float(record["z"]))
    var kind:=str(record["id"])
    if kind in ["CUSTODY","PRISON_CELL"]:
        _custody_cell(kind=="PRISON_CELL")
        return
    if kind=="PRISON_YARD":
        _prison_yard()
        return
    var accent:=Color("#8d9f9b")
    match kind:
        "MARKET","BAKERY":accent=Color("#a58862")
        "SCHOOL","LIBRARY":accent=Color("#95a97c")
        "CLINIC":accent=Color("#8eb6bb")
        "WORKSHOP","FACTORY":accent=Color("#788592")
        "CAFE":accent=Color("#a27b62")
    _box(Vector3(0,-0.15,0),Vector3(14.0,0.3,14.0),Color("#b0a89b"))
    _box(Vector3(0,3.4,0),Vector3(14.0,0.25,14.0),Color("#dad7ce"))
    _box(Vector3(0,1.65,-7),Vector3(14,3.3,0.25),accent)
    _box(Vector3(-7,1.65,0),Vector3(0.25,3.3,14),accent)
    _box(Vector3(7,1.65,0),Vector3(0.25,3.3,14),accent)
    _box(Vector3(0,1.65,7),Vector3(14,3.3,0.25),accent)
    _box(Vector3(0,1.05,6.83),Vector3(1.8,2.1,0.12),Color("#655445"),false)
    for x in [-0.96,0.96]:
        _box(Vector3(x,1.10,6.75),Vector3(0.11,2.2,0.13),Color("#403a32"),false)
    _box(Vector3(0,2.16,6.75),Vector3(2.03,0.12,0.13),Color("#403a32"),false)
    _box(Vector3(0.68,1.02,6.70),Vector3(0.15,0.28,0.05),Color("#8e9292"),false)
    _box(Vector3(0.58,1.05,6.61),Vector3(0.24,0.06,0.11),Color("#c0c4c2"),false)
    if kind!="HOME":
        var exit_sign:=Label3D.new()
        exit_sign.text="USCITA"
        exit_sign.font_size=36
        exit_sign.pixel_size=0.005
        exit_sign.outline_size=0
        exit_sign.modulate=Color("#e1f1e4")
        exit_sign.position=Vector3(0,2.43,6.66)
        exit_sign.rotation.y=PI
        add_child(exit_sign)
    if kind=="HOME":
        _home()
        var family: Dictionary=record.get("familyScene",{})
        if int(family.get("children",0))>0 or bool(record.get("childhood",false)):_child_toys()
        sync_family_decor(family)
        return
    if kind=="PORTICI":
        _sign("TATTOO STUDIO / STUDIO TATUAGGI · F",Vector3(0,2.5,-6.7))
        _box(Vector3(0,0.75,-3.0),Vector3(1.0,0.3,2.2),Color("#35414c"))
        _box(Vector3(0,0.35,-3.0),Vector3(0.4,0.7,0.5),Color("#5c6871"))
        _box(Vector3(-4,0.9,-4),Vector3(2,1.8,0.6),Color("#65574f"))
        return
    if kind in ["PIZZERIA","GELATERIA","RESTAURANT","PHARMACY","BARBERSHOP","SUPERMARKET","HOTEL"]:
        _commercial_venue(kind)
        return
    # Back-wall furnishings leave the resident grid and central aisle clear.
    match kind:
        "MARKET","BAKERY","LIBRARY":
            for x in [-4.8,0.0,4.8]:
                _box(Vector3(x,0.95,-5.85),Vector3(3.3,1.9,0.75),Color("#795e47"))
                for y in [0.55,1.15,1.75]:
                    _box(Vector3(x,y,-5.38),Vector3(3.15,0.09,0.28),Color("#ded4ba"),false)
                    for i in range(6):
                        _box(Vector3(x-1.3+i*0.5,y+0.18,-5.35),Vector3(0.28,0.3,0.24),accent,false)
        "SCHOOL":
            _box(Vector3(0,1.85,-6.8),Vector3(6.8,1.55,0.12),Color("#29443b"),false)
            for x in [-4.5,4.5]:
                _box(Vector3(x,0.45,-5.8),Vector3(2.7,0.9,0.8),Color("#997852"))
        "CLINIC":
            for x in [-4.5,4.5]:
                _box(Vector3(x,0.43,-5.6),Vector3(2.4,0.86,1.5),Color("#dde6e7"))
                _box(Vector3(x,0.94,-5.8),Vector3(1.95,0.17,1.05),Color("#eef1ec"))
            _box(Vector3(0,0.55,-5.8),Vector3(2.0,1.1,0.8),Color("#e4e7e2"))
        "WORKSHOP","FACTORY":
            for x in [-4.5,0.0,4.5]:
                _box(Vector3(x,0.6,-5.8),Vector3(2.8,1.2,1.05),Color("#4c606c"))
                _box(Vector3(x,1.35,-5.8),Vector3(2.9,0.2,1.2),Color("#b1b4b5"))
        _:
            for x in [-4.5,0.0,4.5]:
                _box(Vector3(x,0.55,-5.8),Vector3(2.7,1.1,1),Color("#9c7853"))
    # Match the authoritative Java station grid: staff behind counters,
    # and children seated at individual classroom desks.
    for i in range(6):
        var x: float=-5.0+i*2.0
        var color:=Color("#b89b76")
        if kind in ["WORKSHOP","FACTORY"]:color=Color("#536873")
        elif kind=="CLINIC":color=Color("#dce5e2")
        _box(Vector3(x,0.45,-3.65),Vector3(1.5,0.9,0.62),color)
        _box(Vector3(x,0.94,-3.65),Vector3(1.58,0.08,0.7),Color("#d8c9ad"))
        if kind in ["OFFICE","LIBRARY"]:
            _box(Vector3(x,1.17,-3.65),Vector3(0.58,0.43,0.12),Color("#353f45"),false)
        elif kind in ["WORKSHOP","FACTORY"]:
            _box(Vector3(x,1.02,-3.65),Vector3(0.35,0.14,0.25),Color("#7b8387"),false)
        elif kind in ["MARKET","BAKERY","CAFE"]:
            _box(Vector3(x,1.08,-3.65),Vector3(0.4,0.25,0.28),Color("#5d676b"),false)
    if kind=="SCHOOL":
        for i in range(12):
            var x: float=-4.5+(i%4)*3
            var z: float=-1.2+floori(i/4.0)*2.2
            _box(Vector3(x,0.55,z-0.65),Vector3(1.45,0.10,0.58),Color("#b99b76"))
            for dx in [-0.58,0.58]:
                _box(Vector3(x+dx,0.27,z-0.65),Vector3(0.10,0.54,0.45),Color("#59686a"))
            _box(Vector3(x,0.34,z+0.05),Vector3(0.55,0.12,0.52),Color("#72887a"))
            _box(Vector3(x,0.65,z+0.29),Vector3(0.55,0.52,0.10),Color("#72887a"))
            _box(Vector3(x,0.62,z-0.65),Vector3(0.34,0.03,0.24),Color("#ebe0c7"),false)
    if kind=="CAFE":
        _sign("BAR CENTRALE · 07:00–21:00 · F",Vector3(0,2.45,-6.65))
        for x in [-5.7,5.7]:
            for z in [1.1,4.3]:
                _box(Vector3(x,0.74,z),Vector3(0.95,0.08,0.95),Color("#967453"))
                _box(Vector3(x,0.36,z),Vector3(0.13,0.72,0.13),Color("#555c5d"))
                for dz in [-0.72,0.72]:
                    _box(Vector3(x,0.43,z+dz),Vector3(0.43,0.09,0.42),Color("#835e47"))
                    _box(Vector3(x,0.20,z+dz),Vector3(0.10,0.40,0.10),Color("#555c5d"))
        _box(Vector3(0,1.28,-5.8),Vector3(1.0,0.48,0.65),Color("#6e7e81"))
        _box(Vector3(0,1.08,-5.42),Vector3(0.82,0.08,0.25),Color("#b8b9b3"),false)
    if kind=="OFFICE":_office()
    if kind=="WORKSHOP":
        _fire_station()
        _workshop_bays()
        _workshop_desk()
    for x in [-3.5,3.5]:
        var lamp:=OmniLight3D.new()
        lamp.position=Vector3(x,2.9,0)
        lamp.light_energy=1.5
        lamp.omni_range=12
        add_child(lamp)
        _box(Vector3(x,3.12,0),Vector3(1.7,0.12,0.65),Color("#f5ecd5"),false)
    _sign(str(record.get("label","")),Vector3(0,2.9,-6.72))

func _commercial_venue(kind: String) -> void:
    var wood:=Color("#967353")
    var steel:=Color("#75828a")
    var cream:=Color("#e8e2cf")
    var names: Dictionary={"PIZZERIA":"PIZZERIA","GELATERIA":"GELATERIA","RESTAURANT":"RISTORANTE","PHARMACY":"FARMACIA","BARBERSHOP":"BARBIERE","SUPERMARKET":"SUPERMERCATO","HOTEL":"ALBERGO"}
    _sign(str(names[kind])+" · F",Vector3(0,2.65,-6.65))
    # Match the shared Java staff positions at z=-4.7; keep the central aisle clear.
    for i in range(6):
        var x: float=-5.0+i*2.0
        _box(Vector3(x,0.45,-3.65),Vector3(1.7,0.9,0.65),cream if kind=="PHARMACY" else wood)
    match kind:
        "PIZZERIA","RESTAURANT":
            _box(Vector3(0,0.8,-6.05),Vector3(2.2,1.6,1.35),Color("#a67153"))
            _box(Vector3(0,0.92,-5.34),Vector3(1.25,0.55,0.06),Color("#353030"),false)
            _box(Vector3(0,1.95,-6.05),Vector3(1.25,0.7,1.0),steel)
            _dining_tables(wood)
        "GELATERIA":
            for i in range(6):
                var x: float=-5.0+i*2.0
                _box(Vector3(x,1.10,-3.65),Vector3(1.65,0.35,0.72),steel)
                for j in range(3):
                    _box(Vector3(x-0.45+j*0.45,1.3,-3.62),Vector3(0.32,0.07,0.38),[Color("#e7b6b0"),Color("#a1ba83"),cream][j],false)
            _dining_tables(wood)
        "PHARMACY","SUPERMARKET":
            for x in [-5.0,0.0,5.0]:
                _box(Vector3(x,1.05,-6.0),Vector3(3.4,2.1,0.55),cream if kind=="PHARMACY" else steel)
                for y in [0.42,0.95,1.48,1.94]:
                    _box(Vector3(x,y,-5.65),Vector3(3.4,0.07,0.6),cream)
                    for j in range(8):
                        var tint: Color=Color("#91b5a0") if kind=="PHARMACY" else [Color("#a75448"),Color("#c9ad67"),Color("#729963")][j%3]
                        _box(Vector3(x-1.4+j*0.4,y+0.14,-5.4),Vector3(0.23,0.24,0.25),tint,false)
            if kind=="SUPERMARKET":
                for x in [-5.7,5.7]:
                    _box(Vector3(x,0.55,1.0),Vector3(0.8,1.1,3.8),steel)
                    for j in range(8):
                        _box(Vector3(x,1.16,-0.6+j*0.45),Vector3(0.38,0.15,0.28),Color("#c9ad67"),false)
        "BARBERSHOP":
            for x in [-4.6,4.6]:
                _box(Vector3(x,1.65,-6.77),Vector3(1.7,1.6,0.07),Color("#aebfc8"),false)
                _box(Vector3(x,0.58,1.0),Vector3(0.68,0.22,0.70),Color("#303e48"))
                _box(Vector3(x,0.94,1.29),Vector3(0.68,0.75,0.19),Color("#303e48"))
                _box(Vector3(x,0.24,1.0),Vector3(0.22,0.48,0.22),steel)
                _box(Vector3(x,0.43,1.0),Vector3(0.95,0.09,0.55),steel)
        "HOTEL":
            _sign("RECEPTION",Vector3(0,2.15,-6.64))
            for x in [-5.5,5.5]:
                _box(Vector3(x,0.38,2.6),Vector3(0.9,0.76,2.6),wood)
                _box(Vector3(x,0.70,2.6),Vector3(1.05,0.18,2.4),cream)
            _box(Vector3(0,1.8,-6.72),Vector3(2.6,0.65,0.1),wood,false)
            for i in range(8):
                _box(Vector3(-1.1+i*0.31,1.8,-6.62),Vector3(0.13,0.2,0.08),steel,false)
    for x in [-3.5,3.5]:
        var lamp:=OmniLight3D.new()
        lamp.position=Vector3(x,2.9,0)
        lamp.light_energy=0.85
        lamp.omni_range=12
        add_child(lamp)

func _dining_tables(wood: Color) -> void:
    for x in [-5.7,5.7]:
        for z in [1.4,4.1]:
            _box(Vector3(x,0.74,z),Vector3(0.95,0.08,0.95),wood)
            _box(Vector3(x,0.36,z),Vector3(0.13,0.72,0.13),Color("#555c5d"))
            for dz in [-0.72,0.72]:
                _box(Vector3(x,0.43,z+dz),Vector3(0.43,0.09,0.42),wood)
                _box(Vector3(x,0.20,z+dz),Vector3(0.10,0.40,0.10),Color("#555c5d"))

func _workshop_desk() -> void:
    # Compact reception desk against the rear wall, outside the two lift bays.
    _box(Vector3(0,1.52,-5.65),Vector3(.66,.38,.08),Color("#263640"),false)
    _box(Vector3(0,1.30,-5.65),Vector3(.12,.12,.19),Color("#343c41"),false)
    _box(Vector3(0,1.52,-5.59),Vector3(.58,.29,.025),Color("#4f8586"),false)
    _box(Vector3(0,1.48,-5.36),Vector3(.52,.035,.16),Color("#343c41"),false)
    _sign("ACCETTAZIONE · E",Vector3(0,2.18,-5.55))

func _workshop_bays() -> void:
    for index in range(2):
        var x: float=-3.35 if index==0 else 3.35
        var steel:=Color("#35536b")
        _box(Vector3(x,.045,2.0),Vector3(3.1,.09,5.6),Color("#343c41"))
        for side in [-1.0,1.0]:
            _box(Vector3(x+side*1.52,1.18,2.0),Vector3(.18,2.36,.24),steel)
            _box(Vector3(x+side*1.30,.16,2.0),Vector3(.24,.18,4.7),Color("#a1a6a8"))
            _box(Vector3(x+side*1.52,.055,2.0),Vector3(.38,.11,.48),Color("#cba64d"))
        for z in [-.82,4.82]:
            _box(Vector3(x,.014,z),Vector3(3.2,.018,.08),Color("#d4ab46"),false)
        var label:=Label3D.new()
        label.position=Vector3(x,2.65,-1.7)
        label.font_size=32
        label.pixel_size=.008
        label.modulate=Color("#e4e6d9")
        label.text="BOX %s · LIBERO" % (index+1)
        add_child(label)
        workshop_labels.append(label)

func sync_workshop_bays(records: Array,traffic_source: Node3D) -> void:
    if workshop_labels.size()!=2:return
    var seen: Dictionary={}
    for record in records:
        var index:=int(record.get("index",-1))
        if index<0 or index>=2:continue
        var id:=str(record.get("vehicleId",""))
        var key: String=str(index)+":"+id
        if id.is_empty():continue
        seen[key]=true
        var x: float=-3.35 if index==0 else 3.35
        var truck: bool=str(record.get("kind",""))=="TRUCK"
        if not workshop_nodes.has(key):
            var model: Node3D=traffic_source._truck() if truck else traffic_source._car(Color("#637c89"))
            var holder:=Node3D.new()
            holder.position=Vector3(x,.18,2.0)
            model.scale=Vector3.ONE*(.70 if truck else .88)
            holder.add_child(model)
            var collider:=StaticBody3D.new()
            var shape:=CollisionShape3D.new()
            var bounds:=BoxShape3D.new()
            bounds.size=Vector3(1.75,2.25,4.9) if truck else Vector3(1.60,1.25,3.8)
            shape.shape=bounds
            shape.position.y=bounds.size.y*.5
            collider.add_child(shape)
            holder.add_child(collider)
            add_child(holder)
            workshop_nodes[key]=holder
            traffic_source.set_plate(model,str(record.get("plate","")),str(record.get("kind","CAR")))
        workshop_labels[index].text="BOX %s · %s · %s/%s min" % [index+1,record.get("plate",""),record.get("minutes",0),record.get("duration",30)]
    for key in workshop_nodes.keys():
        if not seen.has(key):
            var old: Node3D=workshop_nodes[key]
            remove_child(old)
            old.queue_free()
            workshop_nodes.erase(key)
    for index in range(2):
        var occupied:=false
        for key in seen:
            if str(key).begins_with(str(index)+":"):occupied=true
        if not occupied:workshop_labels[index].text="BOX %s · LIBERO" % (index+1)

func _fire_station() -> void:
    # Shared workshop wing; keep the existing exit and resident grid clear.
    var red:=Color("#a92b2c")
    var steel:=Color("#63717b")
    for z in [-0.8,0.25,1.3,2.35]:
        _box(Vector3(-6.42,1.03,z),Vector3(0.72,2.06,0.94),steel)
        _box(Vector3(-6.02,1.03,z),Vector3(0.045,1.94,0.86),red,false)
        _box(Vector3(-5.98,1.05,z+0.29),Vector3(0.07,0.13,0.07),Color("#c5c9ca"),false)
    _box(Vector3(-6.4,0.28,4.15),Vector3(0.62,0.56,1.4),Color("#594b3b"))
    for i in range(3):
        var reel:=MeshInstance3D.new()
        var mesh:=TorusMesh.new()
        mesh.inner_radius=0.11
        mesh.outer_radius=0.25
        reel.mesh=mesh
        reel.rotation.z=PI/2
        reel.position=Vector3(-6.45,1.55,3.0+i*0.8)
        reel.material_override=_mat(Color("#e1be66"))
        add_child(reel)
    _box(Vector3(6.54,1.45,2.1),Vector3(0.12,1.85,3.6),Color("#303940"),false)
    fire_board=Label3D.new()
    fire_board.rotation.y=-PI/2
    fire_board.position=Vector3(6.45,1.5,2.1)
    fire_board.font_size=40
    fire_board.pixel_size=0.008
    fire_board.modulate=Color("#f5ead5")
    add_child(fire_board)
    update_fire_board({})

func update_fire_board(state: Dictionary) -> void:
    if not is_instance_valid(fire_board):return
    fire_board.text="VIGILI DEL FUOCO\nEquipment / Attrezzatura: %s%%\nCrew / Squadra: %s available · %s assigned\n%s\nF · Maintenance / Manutenzione" % [state.get("equipment",100),state.get("available",0),state.get("assigned",0),state.get("status","NONE")]

func _office() -> void:
    # Real Java office workers occupy the existing back-row stations. The
    # front workbenches are reserved for player interaction, not fake employees.
    for x in [-4.0,4.0]:
        _box(Vector3(x,0.83,2.8),Vector3(2.3,0.12,1.1),Color("#b6a68d"))
        for dx in [-1.02,1.02]:
            _box(Vector3(x+dx,0.4,2.8),Vector3(0.12,0.8,1.0),Color("#43515b"))
        _box(Vector3(x,1.13,2.4),Vector3(0.12,0.48,0.12),Color("#303b45"),false)
        _box(Vector3(x,1.43,2.39),Vector3(1.12,0.68,0.12),Color("#26343e"),false)
        _box(Vector3(x,1.43,2.46),Vector3(1.04,0.59,0.02),Color("#477c91"),false)
        _box(Vector3(x,0.92,3.02),Vector3(0.72,0.055,0.27),Color("#36444c"),false)
        _box(Vector3(x+0.58,0.92,3.04),Vector3(0.13,0.065,0.22),Color("#36444c"),false)
        _box(Vector3(x-0.9,0.27,2.4),Vector3(0.35,0.54,0.55),Color("#26333d"))
        _box(Vector3(x+1.35,0.23,4.1),Vector3(0.5,0.46,0.5),Color("#607e82"))
        var prompt:=Label3D.new()
        prompt.text="PC · E"
        prompt.font_size=36
        prompt.pixel_size=0.008
        prompt.position=Vector3(x,1.95,2.46)
        prompt.modulate=Color("#e1edf0")
        add_child(prompt)
    _box(Vector3(0,2.0,-6.7),Vector3(5.8,1.4,0.13),Color("#293e4a"),false)
    task_board=Label3D.new()
    task_board.font_size=34
    task_board.pixel_size=0.007
    task_board.position=Vector3(0,2.0,-6.60)
    task_board.modulate=Color("#dce9e8")
    add_child(task_board)
    update_work_board({})

func update_work_board(work: Dictionary) -> void:
    if not is_instance_valid(task_board):return
    var lines: PackedStringArray=["BORGO DIGITAL · PROJECT BOARD"]
    for project in work.get("projects",[]):
        lines.append("%s · %s" % [project.get("title",""),project.get("phase","")])
    if lines.size()==1:lines.append("IT workspace · access requires qualification")
    var words: String="\n".join(lines)
    if words!=task_board_text:
        task_board_text=words
        task_board.text=words

func _child_toys() -> void:
    _box(Vector3(-4.5,.07,.6),Vector3(1.8,.06,1.6),Color("#9eaece"),false)
    for i in range(5):
        _box(Vector3(-5.05+i*.24,.19,.3),Vector3(.20,.22,.20),[Color("#db6556"),Color("#e4b94a"),Color("#57a981"),Color("#598ed0"),Color("#c98db7")][i],false)
    _box(Vector3(-4.65,.19,.95),Vector3(.50,.18,.25),Color("#c34a40"),false)
    _box(Vector3(-4.70,.33,.95),Vector3(.22,.15,.23),Color("#ead8a8"),false)
    for x in [-4.83,-4.47]:
        for z in [.81,1.09]:_box(Vector3(x,.13,z),Vector3(.12,.18,.09),Color("#34363a"),false)

func _home() -> void:
    # Four functional zones around an unobstructed central hallway.
    var wood:=Color("#b38c62")
    var linen:=Color("#e3dfd1")
    var tiles:=Color("#b7c7c4")
    _box(Vector3(-3.5,0.025,-3.5),Vector3(6.5,0.05,6.5),Color("#b8a083"),false)
    _box(Vector3(3.5,0.025,-3.5),Vector3(6.5,0.05,6.5),tiles,false)
    _box(Vector3(-3.5,0.025,3.5),Vector3(6.5,0.05,6.5),Color("#c3ad91"),false)
    _box(Vector3(3.5,0.025,3.5),Vector3(6.5,0.05,6.5),Color("#d1d6d3"),false)
    # Bedroom: bed, pillows and wardrobe.
    _box(Vector3(-4.8,0.32,-5.4),Vector3(2.1,0.64,2.5),wood)
    _box(Vector3(-4.8,0.73,-5.4),Vector3(2,0.20,2.4),linen)
    _box(Vector3(-4.8,0.86,-6.2),Vector3(1.65,0.15,0.5),Color("#f8f3e6"),false)
    _box(Vector3(-2.2,1.0,-6.2),Vector3(1.5,2.0,0.8),wood)
    # Kitchen: counter, sink, hob and refrigerator.
    _box(Vector3(3.3,0.5,-6.15),Vector3(4.0,1.0,0.85),wood)
    _box(Vector3(3.3,1.04,-6.15),Vector3(4.1,0.10,0.95),Color("#9faaa9"))
    _box(Vector3(2.2,1.11,-6.1),Vector3(0.8,0.06,0.55),Color("#67797d"),false)
    _box(Vector3(2.2,1.145,-6.1),Vector3(.65,.018,.41),Color("#3e5056"),false)
    kitchen_tap=Node3D.new()
    kitchen_tap.name="KitchenTap"
    kitchen_tap.position=Vector3(TAP_POSITION.x,1.1,TAP_POSITION.y)
    add_child(kitchen_tap)
    var metal:=StandardMaterial3D.new()
    metal.albedo_color=Color("#b5c2c8")
    metal.metallic=.8
    metal.roughness=.26
    for segment in [Vector3(0,.16,-.24),Vector3(0,.31,-.13),Vector3(0,.27,-.025)]:
        var pipe:=MeshInstance3D.new()
        var cylinder:=CylinderMesh.new()
        cylinder.top_radius=.026
        cylinder.bottom_radius=.026
        cylinder.height=.30 if segment.y<.2 else (.24 if segment.y>.30 else .10)
        pipe.mesh=cylinder
        pipe.position=segment
        if segment.y>.30:pipe.rotation.x=PI/2.0
        pipe.material_override=metal
        kitchen_tap.add_child(pipe)
    var tap_label:=Label3D.new()
    water_label=tap_label
    tap_label.text=Lang.choose("WATER","ACQUA")
    tap_label.font_size=32
    tap_label.pixel_size=.005
    tap_label.position=Vector3(0,.67,-.47)
    tap_label.modulate=Color("#f5f8fc")
    tap_label.outline_size=6
    kitchen_tap.add_child(tap_label)
    tap_stream=MeshInstance3D.new()
    var stream_mesh:=CylinderMesh.new()
    stream_mesh.top_radius=.012
    stream_mesh.bottom_radius=.008
    stream_mesh.height=.19
    tap_stream.mesh=stream_mesh
    tap_stream.position=Vector3(0,.145,-.025)
    tap_stream.material_override=_mat(Color("#8ddcf1"))
    kitchen_tap.add_child(tap_stream)
    tap_stream.hide()
    _box(Vector3(4.4,1.11,-6.1),Vector3(0.85,0.05,0.55),Color("#343739"),false)
    stove_glow=MeshInstance3D.new()
    var burner:=CylinderMesh.new()
    burner.top_radius=.12
    burner.bottom_radius=.12
    burner.height=.015
    stove_glow.mesh=burner
    var hot:=StandardMaterial3D.new()
    hot.albedo_color=Color("#ff682e")
    hot.emission_enabled=true
    hot.emission=Color("#ff682e")
    stove_glow.material_override=hot
    stove_glow.position=Vector3(4.4,1.15,-6.1)
    add_child(stove_glow)
    stove_glow.hide()
    # Hollow cabinet with shelves, a stationary collision envelope and hinged doors.
    _box(Vector3(6.15,1.0,-6.32),Vector3(.9,2,.11),linen)
    for x in [5.75,6.55]:
        _box(Vector3(x,1.0,-5.9),Vector3(.1,2,.84),linen)
    for y in [.08,.55,1.05,1.53,1.96]:
        _box(Vector3(6.15,y,-5.9),Vector3(.8,.075,.84),Color("#e7e8e5"),false)
    var fridge_body:=StaticBody3D.new()
    var fridge_shape:=CollisionShape3D.new()
    var fridge_bounds:=BoxShape3D.new()
    fridge_bounds.size=Vector3(.9,2,.95)
    fridge_shape.shape=fridge_bounds
    fridge_body.position=Vector3(6.15,1,-5.9)
    fridge_body.add_child(fridge_shape)
    add_child(fridge_body)
    fridge_door=Node3D.new()
    fridge_door.position=Vector3(6.57,0,-5.39)
    add_child(fridge_door)
    _fixture_mesh(fridge_door,Vector3(-.42,1.44,0),Vector3(.85,1.08,.08),Color("#e7e8e5"))
    _fixture_mesh(fridge_door,Vector3(-.42,.46,0),Vector3(.85,.83,.08),Color("#d7dbdc"))
    for y in [.70,1.22]:
        _fixture_mesh(fridge_door,Vector3(-.72,y,.1),Vector3(.06,.23,.12),Color("#666e73"))
    # Living room and dining table.
    _box(Vector3(-5.6,0.40,4.8),Vector3(1.5,0.8,2.6),Color("#788a7c"))
    _box(Vector3(-6.12,1.03,4.8),Vector3(0.38,0.85,2.6),Color("#788a7c"))
    _box(Vector3(-3.0,0.47,4.5),Vector3(1.7,0.94,1.1),wood)
    _box(Vector3(-3,1.22,6.55),Vector3(1.8,1.0,0.15),Color("#30373b"),false)
    tv_screen=MeshInstance3D.new()
    var screen:=BoxMesh.new()
    screen.size=Vector3(1.65,.85,.025)
    tv_screen.mesh=screen
    var glow:=StandardMaterial3D.new()
    glow.albedo_color=Color("#5786ad")
    glow.emission_enabled=true
    glow.emission=Color("#5786ad")
    glow.emission_energy_multiplier=.9
    tv_screen.material_override=glow
    tv_screen.position=Vector3(-3,1.22,6.46)
    add_child(tv_screen)
    tv_screen.hide()
    # A dining chair with an open approach from the hallway.
    _box(Vector3(-1.55,.48,4.45),Vector3(.55,.10,.55),wood,false)
    _box(Vector3(-1.28,.82,4.45),Vector3(.08,.65,.55),wood,false)
    for x in [-1.77,-1.33]:
        for z in [4.23,4.67]:
            _box(Vector3(x,.23,z),Vector3(.06,.46,.06),wood,false)
    _box(Vector3(-1.65,1.35,6.72),Vector3(.18,.25,.07),Color("#efebe0"),false)
    switch_indicator=_fixture_mesh(self,Vector3(-1.65,1.35,6.66),Vector3(.08,.12,.05),Color("#8de5a7"))
    # Cleaning equipment near the hallway; bathroom has a clear entry.
    _box(Vector3(-1.8,.62,.1),Vector3(.045,1.2,.045),wood,false)
    _box(Vector3(-1.8,.10,.1),Vector3(.32,.12,.15),Color("#809a9a"),false)
    # Bathroom behind a partition; functional washing is handled by Java.
    _box(Vector3(4.35,1.4,2.7),Vector3(3.4,2.8,0.13),Color("#c4cecc"))
    _box(Vector3(5.6,0.35,5.6),Vector3(1.7,0.7,1.2),linen)
    _box(Vector3(2.2,0.43,6),Vector3(0.7,0.86,0.6),linen)
    _box(Vector3(2.2,1.35,6.72),Vector3(0.7,0.8,0.06),Color("#aec8cb"),false)
    _box(Vector3(6.4,0.45,3.5),Vector3(0.65,0.9,0.65),linen)
    _box(Vector3(6.4,1.0,3.78),Vector3(.5,.35,.22),linen,false)
    _box(Vector3(5.6,2.25,5.6),Vector3(.25,.08,.25),Color("#abb9bf"),false)
    shower_stream=CPUParticles3D.new()
    shower_stream.position=Vector3(5.6,2.15,5.6)
    shower_stream.amount=35
    shower_stream.lifetime=.55
    shower_stream.direction=Vector3.DOWN
    shower_stream.spread=16.0
    shower_stream.gravity=Vector3(0,-5,0)
    shower_stream.initial_velocity_min=2.0
    shower_stream.initial_velocity_max=3.5
    var drop:=SphereMesh.new()
    drop.radius=.014
    drop.height=.028
    drop.material=_mat(Color("#8ddcf1"))
    shower_stream.mesh=drop
    shower_stream.emitting=false
    add_child(shower_stream)
    _box(Vector3(2.2,.45,4.5),Vector3(.65,.9,.65),Color("#e2e6e5"))
    var washer_window:=MeshInstance3D.new()
    var round_window:=CylinderMesh.new()
    round_window.top_radius=.23
    round_window.bottom_radius=.23
    round_window.height=.045
    washer_window.mesh=round_window
    washer_window.rotation.z=PI/2.0
    washer_window.position=Vector3(1.85,.43,4.5)
    washer_window.material_override=_mat(Color("#445b69"))
    add_child(washer_window)
    washer_drum=Node3D.new()
    washer_drum.position=Vector3(1.81,.43,4.5)
    add_child(washer_drum)
    for i in range(3):
        var angle:=TAU*float(i)/3.0
        var spoke:=_fixture_mesh(washer_drum,Vector3(0,sin(angle)*.10,cos(angle)*.10),Vector3(.025,.055,.085),Color("#a6bdc6"))
        spoke.rotation.x=-angle
    for x in [-3.5,3.5]:
        var light:=OmniLight3D.new()
        light.position=Vector3(x,2.95,0)
        light.light_energy=1.7
        light.omni_range=13
        add_child(light)
        home_lights.append(light)
    set_home_lights(true)

# A small closed room, with physical bars spanning the front. No exterior exit.
func _custody_cell(prison: bool=false) -> void:
    var wall:=Color("#899096")
    var metal:=Color("#48535d")
    _box(Vector3(0,-0.15,0),Vector3(4.6,0.3,5.6),Color("#9b9c98"))
    _box(Vector3(0,2.85,0),Vector3(4.6,0.3,5.6),Color("#c1c4c2"))
    _box(Vector3(0,1.35,-2.65),Vector3(4.6,2.7,0.25),wall)
    for side in [-1.0,1.0]:
        _box(Vector3(side*2.2,1.35,0),Vector3(0.25,2.7,5.6),wall)
    for k in range(-10,11):
        _box(Vector3(k*0.2,1.35,2.65),Vector3(0.055,2.7,0.09),metal)
    for y in [0.15,1.05,2.55]:
        _box(Vector3(0,y,2.65),Vector3(4.4,0.09,0.12),metal)
    _box(Vector3(1.5,0.26,-1.25),Vector3(0.85,0.52,2.1),metal)
    _box(Vector3(1.5,0.59,-1.25),Vector3(0.82,0.14,2.0),Color("#b7b6a9"),false)
    _box(Vector3(1.5,0.70,-1.97),Vector3(0.65,0.13,0.43),Color("#d3d1c4"),false)
    _box(Vector3(-1.65,0.38,-1.95),Vector3(0.65,0.76,0.62),Color("#d5dadb"))
    _box(Vector3(-1.65,0.84,-1.95),Vector3(0.60,0.12,0.57),Color("#aeb8ba"),false)
    _box(Vector3(0,-0.15,3.95),Vector3(4.6,0.3,2.6),Color("#858b8c"))
    _box(Vector3(0,2.85,3.95),Vector3(4.6,0.3,2.6),Color("#b9c0c1"))
    _box(Vector3(0,1.35,5.2),Vector3(4.6,2.7,0.25),wall)
    for side in [-1.0,1.0]:
        _box(Vector3(side*2.2,1.35,3.95),Vector3(0.25,2.7,2.6),wall)
    _box(Vector3(-1.65,0.98,-1.95),Vector3(0.17,0.15,0.2),metal,false)
    _box(Vector3(-1.5,0.74,0.3),Vector3(0.75,0.10,0.55),metal)
    _box(Vector3(-1.5,0.38,0.3),Vector3(0.08,0.76,0.08),metal)
    _box(Vector3(-1.5,0.82,0.3),Vector3(0.24,0.055,0.32),Color("#76634a"),false)
    _sign("PICCOLINI" if prison else "POLIZIA / POLICE",Vector3(0,2.35,-2.48))
    var light:=OmniLight3D.new()
    light.position=Vector3(0,2.55,0)
    light.light_energy=1.6
    light.omni_range=8
    add_child(light)

# Fictional recreation scene, independent of the real institution's layout.
func _prison_yard() -> void:
    var stone:=Color("#a4a6a2")
    var metal:=Color("#53606a")
    var grass:=Color("#77915e")
    _box(Vector3(0,-0.15,0),Vector3(34,0.3,26),Color("#b8b5a8"))
    _box(Vector3(0,2,-13),Vector3(34,4,0.3),stone)
    _box(Vector3(0,2,13),Vector3(34,4,0.3),stone)
    for side in [-1.0,1.0]:
        _box(Vector3(side*17,2,0),Vector3(0.3,4,26),stone)
        for z in [-4.0,3.0,9.0]:
            _box(Vector3(side*14.5,0.42,z),Vector3(0.8,0.15,2.2),Color("#776b58"))
            _box(Vector3(side*14.5,0.18,z-0.75),Vector3(0.6,0.36,0.12),metal)
            _box(Vector3(side*14.5,0.18,z+0.75),Vector3(0.6,0.36,0.12),metal)
    # Central walkways remain unobstructed, including the existing resident positions.
    _box(Vector3(-10,0.018,-2),Vector3(8,0.035,17),grass,false)
    for z in [-8.0,-2.0,4.0]:
        _box(Vector3(-11.5,0.85,z),Vector3(0.26,1.7,0.26),Color("#71563c"))
        var crown:=MeshInstance3D.new()
        var foliage:=SphereMesh.new()
        foliage.radius=1.15
        foliage.height=2.3
        crown.mesh=foliage
        crown.position=Vector3(-11.5,2.3,z)
        crown.material_override=_mat(Color("#4d7443"))
        add_child(crown)
    _sign("GIARDINO / GARDEN",Vector3(-10,2.7,-11.9))
    # Marked multi-use exercise court; paint is non-colliding.
    _box(Vector3(10,0.018,-3),Vector3(9,0.035,13),Color("#8b9b8b"),false)
    for x in [5.6,14.4]:
        _box(Vector3(x,0.04,-3),Vector3(0.07,0.02,12.8),Color("#eeede2"),false)
    for z in [-9.4,-3.0,3.4]:
        _box(Vector3(10,0.04,z),Vector3(8.8,0.02,0.07),Color("#eeede2"),false)
    for x in [8.5,11.5]:
        _box(Vector3(x,1.25,-9),Vector3(0.10,2.5,0.10),metal)
    _box(Vector3(10,2.45,-9),Vector3(3.1,0.10,0.10),metal)
    _sign("SPORT · F",Vector3(10,2.7,-11.9))
    # Open-sided covered reading and work area within the recreation compound.
    _box(Vector3(0,2.95,-9.5),Vector3(9,0.22,5.5),Color("#777f80"))
    for x in [-4.3,4.3]:
        for z in [-12.0,-7.0]:
            _box(Vector3(x,1.45,z),Vector3(0.16,2.9,0.16),metal)
    for x in [-2.5,2.5]:
        _box(Vector3(x,0.75,-10.5),Vector3(2.4,0.15,0.9),Color("#84694e"))
        for dx in [-0.95,0.95]:
            _box(Vector3(x+dx,0.36,-10.5),Vector3(0.12,0.72,0.7),metal)
        _box(Vector3(x,0.42,-9.5),Vector3(1.8,0.15,0.45),Color("#776b58"))
    for i in range(5):
        _box(Vector3(-3.3+i*0.32,0.86,-10.5),Vector3(0.23,0.08,0.36),Color("#6d7e91"),false)
    _sign("LETTURA / READING · F",Vector3(-2.4,2.45,-11.8))
    _sign("LAVORO / WORK · F",Vector3(2.4,2.45,-11.8))
    _sign("PICCOLINI · CORTILE",Vector3(0,2.7,-12.7))
    _sign("RIENTRO / RETURN · E",Vector3(0,2.7,12.7))
    var sun:=DirectionalLight3D.new()
    sun.rotation_degrees=Vector3(-60,-35,0)
    sun.light_energy=0.18
    sun.shadow_enabled=false
    add_child(sun)

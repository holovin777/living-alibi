extends Node3D
## Lightweight camera-relative first-person drinking gesture; purely visual.
var hand: Node3D
var timer: float=0.0
const DURATION: float=2.2

func _ready() -> void:
    hand=Node3D.new()
    add_child(hand)
    var sleeve:=BoxMesh.new()
    sleeve.size=Vector3(.12,.12,.34)
    _mesh(sleeve,Vector3(0,-.03,.14),Color("#485664"))
    var palm:=BoxMesh.new()
    palm.size=Vector3(.12,.09,.12)
    _mesh(palm,Vector3(0,0,-.04),Color("#c69b7c"))
    var cup:=CylinderMesh.new()
    cup.top_radius=.047
    cup.bottom_radius=.039
    cup.height=.12
    _mesh(cup,Vector3(-.045,.075,-.10),Color("#d9e5e9"))
    var water:=CylinderMesh.new()
    water.top_radius=.041
    water.bottom_radius=.041
    water.height=.008
    _mesh(water,Vector3(-.045,.133,-.10),Color("#7fbfdb"))
    hide()

func _mesh(mesh: Mesh,at: Vector3,color: Color) -> void:
    var item:=MeshInstance3D.new()
    item.mesh=mesh
    var mat:=StandardMaterial3D.new()
    mat.albedo_color=color
    mat.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
    item.material_override=mat
    item.position=at
    hand.add_child(item)

func play_action(id: String) -> void:
    if id not in ["tap","drink"]:return
    timer=DURATION
    show()

func cancel() -> void:
    timer=0.0
    hide()

func _process(delta: float) -> void:
    if timer<=0.0:return
    timer=maxf(0.0,timer-delta)
    if timer<=0.0:
        cancel()
        return
    var elapsed:=DURATION-timer
    var lift:=smoothstep(0.0,.65,elapsed)*(1.0-smoothstep(1.45,DURATION,elapsed))
    hand.position=Vector3(.32-.18*lift,-.52+.34*lift,-.55+.18*lift)
    hand.rotation.x=-.55*lift

extends RefCounted
const Lang=preload("res://scripts/GeoLanguage.gd")
const Landscape=preload("res://scripts/GeoLandscape.gd")

static func box(parent: Node3D,at: Vector3,size: Vector3,color: Color,solid: bool=false,angle: float=0.0) -> void:
    var holder:=Node3D.new()
    holder.position=at
    holder.rotation.x=angle
    parent.add_child(holder)
    var mesh:=BoxMesh.new()
    mesh.size=size
    var visual:=MeshInstance3D.new()
    visual.mesh=mesh
    var mat:=StandardMaterial3D.new()
    mat.albedo_color=color
    visual.material_override=mat
    holder.add_child(visual)
    if solid:
        var body:=StaticBody3D.new()
        var bounds:=BoxShape3D.new()
        bounds.size=size
        var shape:=CollisionShape3D.new()
        shape.shape=bounds
        body.add_child(shape)
        holder.add_child(body)

static func sign_at(parent: Node3D,words: String,at: Vector3) -> void:
    var label:=Label3D.new()
    label.text=words
    label.font_size=40
    label.pixel_size=.006
    label.outline_size=5
    label.position=at
    label.billboard=BaseMaterial3D.BILLBOARD_ENABLED
    parent.add_child(label)

static func gift(parent: Node3D,at: Vector3,color: Color) -> void:
    box(parent,at,Vector3(.28,.22,.28),color)
    box(parent,at+Vector3(0,.115,0),Vector3(.07,.02,.29),Color("#f2d272"))
    box(parent,at+Vector3(0,.116,0),Vector3(.29,.02,.07),Color("#f2d272"))

static func holiday_label(holiday: String) -> String:
    match holiday:
        "Christmas":return Lang.choose("Merry Christmas","Buon Natale")
        "New Year":return Lang.choose("Happy New Year","Buon anno")
        "Spring festival":return Lang.choose("Spring festival","Festa di primavera")
    return ""

static func interior(parent: Node3D,scene: Dictionary) -> void:
    if bool(scene.get("careHome",false)):
        sign_at(parent,Lang.choose("Family care home","Casa famiglia"),Vector3(0,2.65,-6.55))
        # Extra compact beds are in the bedroom, away from the exit and toys.
        for i in range(mini(3,maxi(0,int(scene.get("children",0))-1))):
            var z: float=-3.6+i*.98
            box(parent,Vector3(-6.05,.27,z),Vector3(.9,.54,.85),Color("#9b7455"),true)
            box(parent,Vector3(-6.05,.59,z),Vector3(.86,.14,.8),Color("#b6cce0"))
            box(parent,Vector3(-6.05,.70,z-.27),Vector3(.7,.09,.25),Color("#f6ead8"))
    var holiday:=str(scene.get("holiday",""))
    var birthday:=bool(scene.get("birthday",false))
    if holiday.is_empty() and not birthday:return
    sign_at(parent,Lang.choose("Happy birthday!","Buon compleanno!") if birthday else holiday_label(holiday),Vector3(-3.0,2.35,3.8))
    var colors: Array[Color]=[Color("#e37868"),Color("#f3c65e"),Color("#75b9d4"),Color("#91bb77")]
    for i in range(9):
        box(parent,Vector3(-6.0+i*.6,2.78,6.55),Vector3(.24,.17,.07),colors[i%4])
    if birthday:
        box(parent,Vector3(-3,.99,4.5),Vector3(.36,.15,.36),Color("#e8c6a7"))
        for i in range(5):
            box(parent,Vector3(-3.14+i*.07,1.13,4.5),Vector3(.022,.12,.022),colors[i%4])
    if holiday=="Christmas":
        for i in range(5):
            var width: float=1.15-i*.21
            box(parent,Vector3(-6.0,.30+i*.30,2.8),Vector3(width,.29,width),Color("#387449"))
        gift(parent,Vector3(-5.4,.16,2.8),colors[0])
        gift(parent,Vector3(-5.7,.16,2.35),colors[2])
    gift(parent,Vector3(-2.6,1.07,4.5),colors[0])
    gift(parent,Vector3(-3.45,1.07,4.5),colors[2])

static func park_site(part: PackedVector2Array,triangles: PackedInt32Array,nearby: Array) -> Vector2:
    # Only choose a footprint completely inside a mapped park and clear of roads.
    for i in range(0,mini(triangles.size(),90),3):
        var center: Vector2=(part[triangles[i]]+part[triangles[i+1]]+part[triangles[i+2]])/3.0
        var clear:=true
        for offset in [Vector2.ZERO,Vector2(-3,-2),Vector2(3,-2),Vector2(-3,2),Vector2(3,2)]:
            var point: Vector2=center+offset
            if not Geometry2D.is_point_in_polygon(point,part) or not Landscape.clear_of_paths(point,nearby):
                clear=false
                break
        if clear:return center
    return Vector2.INF

static func playground(parent: Node3D) -> void:
    var blue:=Color("#4d91ad")
    var red:=Color("#bd6050")
    var yellow:=Color("#e7b74d")
    box(parent,Vector3(0,.04,0),Vector3(6,.06,4),Color("#c8af85"))
    for x in [-2.6,-.8]:
        for z in [-.8,.8]:
            box(parent,Vector3(x,1.05,z),Vector3(.10,2.1,.10),blue,true)
    box(parent,Vector3(-1.7,2.12,0),Vector3(1.9,.11,.11),blue,true)
    for x in [-2.1,-1.3]:
        for dx in [-.24,.24]:box(parent,Vector3(x+dx,1.25,0),Vector3(.03,1.6,.03),Color("#585e61"))
        box(parent,Vector3(x,.48,0),Vector3(.55,.10,.33),yellow)
    for z in [-.6,.6]:
        box(parent,Vector3(1.4,.78,z),Vector3(.10,1.56,.10),red,true)
    box(parent,Vector3(1.4,1.56,0),Vector3(.72,.12,1.2),yellow,true)
    box(parent,Vector3(1.4,.85,1.1),Vector3(.72,.10,1.8),blue,false,.75)
    for i in range(5):box(parent,Vector3(1.4,.28+i*.25,-.95),Vector3(.65,.07,.10),red)
    sign_at(parent,Lang.choose("Playground","Area giochi"),Vector3(0,2.3,-1.6))

static func square(parent: Node3D,holiday: String) -> void:
    # High, non-colliding decorative lanterns; never block square traffic.
    sign_at(parent,holiday_label(holiday),Vector3(0,4.4,0))
    var colors: Array[Color]=[Color("#f8d183"),Color("#e47f65"),Color("#8fc7dd")]
    for i in range(13):
        var x: float=(i-6)*.8
        var y: float=4.2+absf(x)*.07
        box(parent,Vector3(x,y,0),Vector3(.24,.33,.24),colors[i%3])

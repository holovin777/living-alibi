extends RefCounted
## Reusable straight flight. Coordinates are world metres, not a surveyed plan.
## Visual treads and continuous collision ramp are intentionally separate so
## CharacterBody3D can ascend without jumping or teleporting.

static func flight(start: Vector3, finish: Vector3, width: float, count: int) -> Dictionary:
    var flat:=Vector3(finish.x-start.x,0,finish.z-start.z)
    var run:=flat.length()
    var rise:=finish.y-start.y
    if count<1 or count>256 or width<1.0 or run<.5 or rise<=0.0 or rise/count>.25 or run/count<.20 or rise/run>.8:
        return {}
    var forward:=flat/run
    var side:=Vector3(-forward.z,0,forward.x)*width*.5
    var treads:=PackedVector3Array()
    var collision:=PackedVector3Array()
    for i in range(count):
        var lo:=start+forward*(run*float(i)/count)
        var hi:=start+forward*(run*float(i+1)/count)
        var y0:=start.y+rise*float(i)/count
        var y1:=start.y+rise*float(i+1)/count
        lo.y=y1
        hi.y=y1
        _quad(treads,lo-side,hi-side,hi+side,lo+side)
        var foot:=lo
        foot.y=y0
        _quad(treads,foot-side,lo-side,lo+side,foot+side)
        # Side skirts close the exposed edge of each step to the base.
        var bottom_a:=lo
        var bottom_b:=hi
        bottom_a.y=start.y
        bottom_b.y=start.y
        _quad(treads,bottom_a-side,bottom_b-side,hi-side,lo-side)
        _quad(treads,bottom_b+side,bottom_a+side,lo+side,hi+side)
    # Both faces are included to avoid depending on the chosen triangle winding.
    _quad(collision,start-side,finish-side,finish+side,start+side)
    _quad(collision,start+side,finish+side,finish-side,start-side)
    return {"visual":treads,"collision":collision,"rise":rise,"run":run,"count":count,"width":width}

static func _quad(out: PackedVector3Array,a: Vector3,b: Vector3,c: Vector3,d: Vector3) -> void:
    out.append_array(PackedVector3Array([a,b,c,a,c,d]))

static func make(parent: Node3D, geometry: Dictionary) -> StaticBody3D:
    if geometry.is_empty():return null
    var body:=StaticBody3D.new()
    body.name="CastleStairFlight"
    var mesh_builder:=SurfaceTool.new()
    mesh_builder.begin(Mesh.PRIMITIVE_TRIANGLES)
    for v in geometry["visual"]:mesh_builder.add_vertex(v)
    mesh_builder.generate_normals()
    var model:=MeshInstance3D.new()
    model.mesh=mesh_builder.commit()
    var mat:=StandardMaterial3D.new()
    mat.albedo_color=Color("#b9ad99")
    mat.roughness=.94
    mat.cull_mode=BaseMaterial3D.CULL_DISABLED
    model.material_override=mat
    body.add_child(model)
    var shape:=ConcavePolygonShape3D.new()
    shape.set_faces(geometry["collision"])
    var collider:=CollisionShape3D.new()
    collider.shape=shape
    body.add_child(collider)
    parent.add_child(body)
    return body

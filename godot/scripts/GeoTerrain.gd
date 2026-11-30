extends RefCounted
## Shared positive-height surface. Empty manifest keeps the city flat.
var triangles: Array[PackedVector3Array]=[]

func configure(records: Array) -> bool:
    triangles.clear()
    var validated: Array[PackedVector3Array]=[]
    for raw in records:
        if not raw is Array or raw.size()!=3:return false
        var tri:=PackedVector3Array()
        for point in raw:
            if not point is Array or point.size()!=3:return false
            for c in point:
                if not (c is float or c is int) or not is_finite(float(c)):return false
            var v:=Vector3(float(point[0]),float(point[1]),float(point[2]))
            if v.y<0.0 or v.y>100.0:return false
            tri.append(v)
        var normal: Vector3=(tri[1]-tri[0]).cross(tri[2]-tri[0])
        if normal.length_squared()<.000001 or absf(normal.normalized().y)<.78:return false
        validated.append(tri)
    triangles=validated
    return true

func height_at(point: Vector2) -> float:
    var height:=0.0
    for tri in triangles:
        var a:=Vector2(tri[0].x,tri[0].z)
        var b:=Vector2(tri[1].x,tri[1].z)
        var c:=Vector2(tri[2].x,tri[2].z)
        var denominator: float=(b-a).cross(c-a)
        if absf(denominator)<.000001:continue
        var u: float=(point-a).cross(c-a)/denominator
        var v: float=(b-a).cross(point-a)/denominator
        if u>=-.00001 and v>=-.00001 and u+v<=1.00001:
            height=maxf(height,tri[0].y*(1.0-u-v)+tri[1].y*u+tri[2].y*v)
    return height

func point_at(point: Vector2,offset: float=0.0) -> Vector3:
    return Vector3(point.x,height_at(point)+offset,point.y)

func collision_vertices() -> PackedVector3Array:
    var result:=PackedVector3Array()
    for tri in triangles:
        result.append_array(tri)
        result.append_array(PackedVector3Array([tri[2],tri[1],tri[0]]))
    return result

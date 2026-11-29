extends RefCounted
## Matches the procedural facade's ground-floor door on its first edge.
static func door(feature: Dictionary) -> Dictionary:
    var points: Array=feature.get("points",[])
    if points.size()<3:return {}
    var kind:=str(feature.get("kind","yes"))
    if kind in ["garage","garages","shed","roof","ruins","church","chapel","industrial","warehouse","retail","commercial","supermarket","shop"]:return {}
    var a:=Vector2(float(points[0][0]),float(points[0][1]))
    var b:=Vector2(float(points[1][0]),float(points[1][1]))
    var length:=a.distance_to(b)
    var height:=float(feature.get("height",0))
    if length<3.2 or height/maxi(1,clampi(roundi(height/3.2),1,12))<2.0:return {}
    var area:=0.0
    for i in range(points.size()):
        var p: Array=points[i]
        var q: Array=points[(i+1)%points.size()]
        area+=float(p[0])*float(q[1])-float(q[0])*float(p[1])
    var tangent: Vector2=(b-a)/length
    var normal:=Vector2(tangent.y,-tangent.x) if area>=0.0 else Vector2(-tangent.y,tangent.x)
    var columns:=clampi(floori(length/3.0),1,14)
    var middle:=a.lerp(b,(float(floori(columns/2.0))+0.5)/columns)
    return {"door":middle,"normal":normal,"spawn":middle+normal*1.6}

static func candidates(buildings: Array,anchor: Vector2) -> Array[Dictionary]:
    var result: Array[Dictionary]=[]
    for feature in buildings:
        if not feature is Dictionary:continue
        var item:=door(feature)
        if item.is_empty():continue
        var spawn: Vector2=item["spawn"]
        if spawn.distance_to(anchor)<=15.0:result.append(item)
    result.sort_custom(func(a: Dictionary,b: Dictionary):return anchor.distance_squared_to(a["spawn"])<anchor.distance_squared_to(b["spawn"]))
    return result

# A stable residential entrance, including a synthetic facade door where the
# ordinary procedural first-edge door is too far from the server anchor.
static func home_door(buildings: Array,anchor: Vector2) -> Dictionary:
    var existing:=candidates(buildings,anchor)
    if not existing.is_empty():return existing[0]
    var best: Dictionary={}
    var distance: float=15.0
    for feature in buildings:
        if not feature is Dictionary:continue
        var points: Array=feature.get("points",[])
        if points.size()<3 or float(feature.get("height",0))<2.5:continue
        if str(feature.get("kind","yes")) in ["garage","garages","shed","roof","ruins","church","chapel","industrial","warehouse","retail","commercial","supermarket","shop"]:continue
        var area: float=0.0
        for i in range(points.size()):
            var a:=Vector2(float(points[i][0]),float(points[i][1]))
            var b:=Vector2(float(points[(i+1)%points.size()][0]),float(points[(i+1)%points.size()][1]))
            area+=a.cross(b)
        for i in range(points.size()):
            var a:=Vector2(float(points[i][0]),float(points[i][1]))
            var b:=Vector2(float(points[(i+1)%points.size()][0]),float(points[(i+1)%points.size()][1]))
            var length:=a.distance_to(b)
            if length<2.5:continue
            var tangent: Vector2=(b-a)/length
            var normal:=Vector2(tangent.y,-tangent.x) if area>=0.0 else Vector2(-tangent.y,tangent.x)
            var middle:=a+tangent*clampf((anchor-a).dot(tangent),1.1,length-1.1)
            var spawn:=middle+normal*1.6
            var d:=spawn.distance_to(anchor)
            if d<distance:
                distance=d
                best={"door":middle,"normal":normal,"spawn":spawn,"synthetic":true}
    return best

static func clear_of_vehicles(at: Vector2, vehicles: Array[Vector2]) -> bool:
    for car in vehicles:
        if at.distance_to(car)<4.5:return false
    return true

static func fallback_candidates(origin: Vector2, leaving: bool) -> Array[Vector2]:
    var result: Array[Vector2]=[]
    if not leaving:result.append(origin)
    for ring in range(1,21):
        for step in range(16):
            var angle:=TAU*float(step)/16.0
            result.append(origin+Vector2(cos(angle),sin(angle))*float(ring))
    return result

extends RefCounted
## Local first-person seating. Never move the physical player into furniture.
## Occupancy is read from the current authoritative NPC snapshot.

static func nearest(tables: Array,position: Vector2,actors: Array) -> Dictionary:
    var best:=.62
    var chosen: Dictionary={}
    for table in tables:
        if not table is Dictionary:continue
        var raw: Array=table.get("point",[])
        if raw.size()!=2:continue
        var center:=Vector2(float(raw[0]),float(raw[1]))
        for side in [-1.0,1.0]:
            var sign_num:=float(side)
            var chair:=center+Vector2(sign_num*.64,0)
            var approach:=center+Vector2(sign_num*1.45,0)
            var distance:=position.distance_to(approach)
            if distance>=best or occupied(chair,actors):continue
            best=distance
            chosen={"id":str(table.get("id",""))+":"+str(int(side)),"chair":chair,"approach":approach,"heading":sign_num*PI*.5}
    return chosen

static func occupied(chair: Vector2,actors: Array) -> bool:
    for actor in actors:
        if not actor is Dictionary:continue
        if str(actor.get("pose",""))!="TERRACE_SIT":continue
        var at:=Vector2(float(actor.get("x",INF)),float(actor.get("z",INF)))
        if at.distance_to(chair)<.45:return true
    return false

static func allowed(world: Dictionary,minute: int) -> bool:
    if minute<420 or minute>=1260 or bool(world.get("confined",false)) or bool(world.get("cycling",false)) or not bool(world.get("alive",true)):return false
    var weather: Dictionary=world.get("weather",{})
    if bool(weather.get("raining",false)) or bool(weather.get("snowing",false)):return false
    if bool(world.get("rebirth",false)):
        var life: Dictionary=world.get("life",{})
        if str(life.get("phase",""))!="LINKED_ADULT" or not bool(life.get("canWalk",false)):return false
    return true

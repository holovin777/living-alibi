extends Control
signal destination_selected(point: Vector2)
signal open_requested
const Lang=preload("res://scripts/GeoLanguage.gd")
var route:=PackedVector2Array()
var player:=Vector2.ZERO
var district: Dictionary={}
var heading:=0.0
var origin:=Vector2(45.3173,8.8579)
var landmarks: Array=[]
var service_landmarks: Array=[]
var home_location: Dictionary={}
func home_point() -> Vector2:
    return Vector2(float(home_location["x"]),float(home_location["z"]))
func focus_home() -> void:
    if home_location.is_empty():return
    following=false
    center=home_point()
    zoom=0.0
    queue_redraw()
var min_point:=Vector2.ZERO
var max_point:=Vector2.ONE
var scale_factor:=1.0
var offset:=Vector2.ZERO
var center:=Vector2.ZERO
var zoom:=0.0
var mini:=false
var following:=true
var dragging:=false
var drag_start:=Vector2.ZERO
var drag_moved:=false
var chunks: Dictionary={}
var chunk_size:=128.0
var lines:=PackedVector2Array()
var label_boxes: Array[Rect2]=[]
var street_name: String=""

func configure(graph: Dictionary, city: Dictionary={}) -> void:
    var points: Dictionary=graph.get("nodes",{})
    if points.is_empty():return
    min_point=Vector2(INF,INF)
    max_point=Vector2(-INF,-INF)
    for id in points:
        var p: Array=points[id]
        var at:=Vector2(float(p[0]),float(p[1]))
        min_point=min_point.min(at)
        max_point=max_point.max(at)
    chunks=city.get("chunks",{})
    chunk_size=float(city.get("chunk_size",128))
    lines.clear()
    if chunks.is_empty():
        for edge in graph.get("edges",[]):
            if points.has(edge["a"]) and points.has(edge["b"]):
                lines.append(_point(points[edge["a"]]))
                lines.append(_point(points[edge["b"]]))
    clip_contents=true
    mouse_filter=Control.MOUSE_FILTER_STOP
    queue_redraw()

static func _point(p: Array) -> Vector2:
    return Vector2(float(p[0]),float(p[1]))

func focus_player() -> void:
    following=true
    center=player
    zoom=0.0
    queue_redraw()

func fit_city() -> void:
    following=false
    center=(min_point+max_point)*0.5
    var span: Vector2=(max_point-min_point).max(Vector2.ONE)
    zoom=minf(maxf(1,size.x-40)/span.x,maxf(1,size.y-80)/span.y)
    queue_redraw()

func _transform_map() -> void:
    if following or mini:center=player
    scale_factor=1.15 if mini else (clampf(size.y/900.0,0.35,2.0) if zoom<=0 else zoom)
    offset=size*0.5-center*scale_factor

func _screen(p: Vector2) -> Vector2:
    return p*scale_factor+offset

func world_at(p: Vector2) -> Vector2:
    return (p-offset)/scale_factor

func _viewport() -> Rect2:
    var top:=27.0 if mini else 55.0
    return Rect2(Vector2(5,top),(size-Vector2(10,top+27)).max(Vector2.ONE))

# Clip segments to the map viewport, including roads crossing the edge.
static func clip_line(a: Vector2,b: Vector2,r: Rect2) -> PackedVector2Array:
    var delta:=b-a
    var lo:=0.0
    var hi:=1.0
    for axis in range(2):
        if absf(delta[axis])<0.00001:
            if a[axis]<r.position[axis] or a[axis]>r.end[axis]:return PackedVector2Array()
        else:
            var t0: float=(r.position[axis]-a[axis])/delta[axis]
            var t1: float=(r.end[axis]-a[axis])/delta[axis]
            lo=maxf(lo,minf(t0,t1))
            hi=minf(hi,maxf(t0,t1))
            if lo>hi:return PackedVector2Array()
    return PackedVector2Array([a+delta*lo,a+delta*hi])

func _add_segment(batch: PackedVector2Array,a: Vector2,b: Vector2,rect: Rect2) -> PackedVector2Array:
    batch.append_array(clip_line(_screen(a),_screen(b),rect))
    return batch

func _draw_label(at: Vector2,label: String,rect: Rect2,color: Color,font_size: int=13) -> void:
    if label.is_empty():return
    var font:=ThemeDB.fallback_font
    var extent:=font.get_string_size(label,HORIZONTAL_ALIGNMENT_LEFT,-1,font_size)
    var bounds:=Rect2(at-Vector2(3,extent.y),extent+Vector2(6,5))
    if not rect.encloses(bounds):return
    for old in label_boxes:
        if old.intersects(bounds):return
    label_boxes.append(bounds)
    draw_rect(bounds,Color("#182b33"))
    draw_string(font,at,label,HORIZONTAL_ALIGNMENT_LEFT,-1,font_size,color)

func _draw() -> void:
    _transform_map()
    var rect:=_viewport()
    draw_rect(Rect2(Vector2.ZERO,size),Color("#182b33"))
    draw_rect(rect,Color("#253b43"))
    label_boxes.clear()
    var main:=PackedVector2Array()
    var side:=PackedVector2Array()
    var foot:=PackedVector2Array()
    var water:=PackedVector2Array()
    var rail:=PackedVector2Array()
    var names: Dictionary={}
    var start: Vector2=world_at(rect.position)
    var end: Vector2=world_at(rect.end)
    var x0:=maxi(floori(start.x/chunk_size)-1,floori(min_point.x/chunk_size)-2)
    var y0:=maxi(floori(start.y/chunk_size)-1,floori(min_point.y/chunk_size)-2)
    var x1:=int(min(floori(end.x/chunk_size)+1,floori(max_point.x/chunk_size)+2))
    var y1:=int(min(floori(end.y/chunk_size)+1,floori(max_point.y/chunk_size)+2))
    # At detailed scales, visit only nearby cached chunks rather than all city edges.
    for y in range(y0,y1+1):
        for x in range(x0,x1+1):
            var chunk: Dictionary=chunks.get("%d,%d" % [x,y],{})
            for record in chunk.get("buildings",[]) if scale_factor>=0.32 else []:
                var poly:=PackedVector2Array()
                var inside:=true
                for raw in record.get("points",[]):
                    var at:=_screen(_point(raw))
                    if not rect.has_point(at):inside=false
                    poly.append(at)
                if inside and poly.size()>=3 and not Geometry2D.triangulate_polygon(poly).is_empty():
                    draw_colored_polygon(poly,Color("#66767b"))
            for record in chunk.get("roads",[]):
                var a:=_point(record["a"])
                var b:=_point(record["b"])
                var kind:=str(record.get("kind",""))
                if kind in ["path","footway","cycleway","steps","track","pedestrian"]:
                    if scale_factor>=0.18:foot=_add_segment(foot,a,b,rect)
                elif kind in ["primary","secondary","tertiary","trunk","motorway"] or float(record.get("width",0))>=7:
                    main=_add_segment(main,a,b,rect)
                else:side=_add_segment(side,a,b,rect)
                var name:=str(record.get("name",""))
                if not mini and scale_factor>=0.55 and not name.is_empty() and rect.has_point(_screen((a+b)*0.5)):
                    if not names.has(name):names[name]=(a+b)*0.5
            for record in chunk.get("water",[]):
                water=_add_segment(water,_point(record["a"]),_point(record["b"]),rect)
            for record in chunk.get("rail",[]):
                rail=_add_segment(rail,_point(record["a"]),_point(record["b"]),rect)
    if chunks.is_empty():
        for j in range(0,lines.size(),2):side=_add_segment(side,lines[j],lines[j+1],rect)
    if water.size()>1:draw_multiline(water,Color("#4e92ad"),maxf(1.0,2.4*scale_factor),true)
    if rail.size()>1:draw_multiline(rail,Color("#a089b1"),1.5,true)
    if foot.size()>1:draw_multiline(foot,Color("#788f90"),1.0,true)
    if side.size()>1:draw_multiline(side,Color("#aebdbb"),clampf(2.0*scale_factor,1.0,4.0),true)
    if main.size()>1:draw_multiline(main,Color("#e6d5ab"),clampf(4.0*scale_factor,1.5,7.0),true)
    if route.size()>1:
        var path:=PackedVector2Array()
        for j in range(route.size()-1):path=_add_segment(path,route[j],route[j+1],rect)
        if path.size()>1:
            draw_multiline(path,Color("#132129"),6.0,true)
            draw_multiline(path,Color("#5ce0ff"),3.5,true)
        var goal:=_screen(route[-1])
        if rect.has_point(goal):draw_circle(goal,5,Color("#f5c86b"))
    var at:=_screen(player)
    if rect.has_point(at):
        draw_circle(at,10,Color("#14242d"))
        draw_circle(at,7,Color("#f4a74d"))
        var forward:=Vector2(-sin(heading),-cos(heading))
        var lateral:=Vector2(-forward.y,forward.x)
        draw_colored_polygon(PackedVector2Array([at+forward*14,at-forward*5+lateral*5,at-forward*5-lateral*5]),Color.WHITE)
        label_boxes.append(Rect2(at-Vector2(17,17),Vector2(34,34)))
    if not home_location.is_empty():
        var actual:=_screen(home_point())
        var inner:=rect.grow(-16)
        var mark:=actual.clamp(inner.position,inner.end)
        var color:=Color("#75e4a0")
        draw_circle(mark,10,Color("#15292b"))
        draw_colored_polygon(PackedVector2Array([mark+Vector2(-8,-1),mark+Vector2(0,-9),mark+Vector2(8,-1)]),color)
        draw_rect(Rect2(mark+Vector2(-5,-1),Vector2(10,8)),color)
        draw_rect(Rect2(mark+Vector2(-1,2),Vector2(3,5)),Color("#15292b"))
        if not mini:
            var label_at:=mark+Vector2(14,-7)
            if label_at.x>rect.end.x-90:label_at.x=mark.x-85
            _draw_label(label_at,Lang.choose("My home","Casa mia"),rect,color,14)
    for item in service_landmarks:
        var mark:=_screen(_point(item["point"]))
        if not rect.has_point(mark):continue
        draw_circle(mark,4.0,Color("#15292b"))
        draw_circle(mark,2.8,Color("#81e0b6"))
        if not mini:
            _draw_label(mark+Vector2(6,-5),str(item.get("name","")),rect,Color("#a9f0ce"),13)
    if not mini:
        for item in landmarks:
            var name:=str(item.get("name",""))
            if scale_factor<0.20 and name!="Piazza Ducale":continue
            var mark:=_screen(_point(item["point"]))
            if rect.has_point(mark):
                draw_circle(mark,3,Color("#ffd687"))
                _draw_label(mark+Vector2(7,-4),name,rect,Color("#ffe1a5"),13)
        var count:=0
        for name in names:
            if count>=45:break
            _draw_label(_screen(names[name])+Vector2(4,-4),name,rect,Color("#e5e9e7"),12)
            count+=1
    var font:=ThemeDB.fallback_font
    var meters:=100.0 if scale_factor>=0.35 else 1000.0
    var bar:=minf(meters*scale_factor,rect.size.x*0.4)
    var bottom:=Vector2(12,size.y-14)
    draw_line(bottom,bottom+Vector2(bar,0),Color.WHITE,2)
    draw_string(font,bottom+Vector2(0,-4),"%d m" % roundi(bar/scale_factor),HORIZONTAL_ALIGNMENT_LEFT,-1,11,Color.WHITE)
    draw_string(font,Vector2(size.x-20,20),"N",HORIZONTAL_ALIGNMENT_LEFT,-1,14,Color.WHITE)
    if mini:
        var title: String=street_name if not street_name.is_empty() else "Vigevano"
        draw_string(font,Vector2(9,19),title,HORIZONTAL_ALIGNMENT_LEFT,size.x-35,13,Color.WHITE)
        draw_string(font,Vector2(size.x-25,size.y-10),"M",HORIZONTAL_ALIGNMENT_LEFT,-1,12,Color.WHITE)
    else:
        var latitude:=origin.x-player.y/111132.0
        var longitude:=origin.y+player.x/(111320.0*cos(deg_to_rad(origin.x)))
        draw_string(font,Vector2(12,20),"VIGEVANO · %.6f, %.6f" % [latitude,longitude],HORIZONTAL_ALIGNMENT_LEFT,-1,15,Color.WHITE)
        draw_string(font,Vector2(12,45),Lang.choose("Wheel: zoom · Drag: move · Click: route · H: home · O: overview","Rotella: zoom · Trascina: sposta · Clic: percorso · H: casa · O: panoramica"),HORIZONTAL_ALIGNMENT_LEFT,-1,13,Color.WHITE)
        draw_string(font,Vector2(size.x-235,size.y-10),"© OpenStreetMap contributors",HORIZONTAL_ALIGNMENT_LEFT,-1,12,Color.WHITE)
    draw_rect(Rect2(Vector2.ZERO,size),Color("#8ca3a6"),false,1.5)

func _gui_input(event: InputEvent) -> void:
    if mini:
        if event is InputEventMouseButton and event.pressed and event.button_index==MOUSE_BUTTON_LEFT:
            open_requested.emit()
            accept_event()
        return
    if event is InputEventMouseButton:
        if event.pressed and event.button_index in [MOUSE_BUTTON_WHEEL_UP,MOUSE_BUTTON_WHEEL_DOWN]:
            _transform_map()
            var anchor:=world_at(event.position)
            zoom=clampf(scale_factor*(1.25 if event.button_index==MOUSE_BUTTON_WHEEL_UP else 0.8),0.035,4.0)
            following=false
            center=anchor-(event.position-size*0.5)/zoom
            queue_redraw()
            accept_event()
        elif event.button_index==MOUSE_BUTTON_LEFT:
            if event.pressed:
                dragging=true
                drag_start=event.position
                drag_moved=false
            else:
                if dragging and not drag_moved and _viewport().has_point(event.position):
                    var target:=world_at(event.position)
                    if not home_location.is_empty():
                        var inner:=_viewport().grow(-16)
                        var mark:=_screen(home_point()).clamp(inner.position,inner.end)
                        if mark.distance_to(event.position)<=16.0:target=home_point()
                    destination_selected.emit(target)
                dragging=false
            accept_event()
    elif event is InputEventMouseMotion and dragging:
        if event.position.distance_to(drag_start)>4:drag_moved=true
        if drag_moved:
            _transform_map()
            following=false
            zoom=scale_factor
            center-=event.relative/scale_factor
            queue_redraw()
        accept_event()

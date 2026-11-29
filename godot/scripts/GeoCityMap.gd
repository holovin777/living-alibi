extends Control
signal destination_selected(point: Vector2)
var lines := PackedVector2Array()
var route := PackedVector2Array()
var player := Vector2.ZERO
var district: Dictionary={}
var heading:=0.0
var origin:=Vector2(45.3173,8.8579)
var landmarks: Array=[]
var min_point := Vector2.ZERO
var max_point := Vector2.ONE
var scale_factor := 1.0
var offset := Vector2.ZERO

func configure(graph: Dictionary) -> void:
    var points: Dictionary=graph.get("nodes",{})
    if points.is_empty():return
    min_point=Vector2(INF,INF)
    max_point=Vector2(-INF,-INF)
    for id in points:
        var p: Array=points[id]
        var v:=Vector2(float(p[0]),float(p[1]))
        min_point=min_point.min(v)
        max_point=max_point.max(v)
    lines.clear()
    for e in graph.get("edges",[]):
        if not points.has(e["a"]) or not points.has(e["b"]):continue
        var a: Array=points[e["a"]]
        var b: Array=points[e["b"]]
        lines.append(Vector2(float(a[0]),float(a[1])))
        lines.append(Vector2(float(b[0]),float(b[1])))
    queue_redraw()

func _transform_map() -> void:
    var span := (max_point-min_point).max(Vector2.ONE)
    var area := (size-Vector2(36,76)).max(Vector2.ONE)
    scale_factor=minf(area.x/span.x,area.y/span.y)
    offset=Vector2(18,40)+(area-span*scale_factor)*0.5-min_point*scale_factor

func _screen(p: Vector2) -> Vector2:
    return p*scale_factor+offset

func _draw() -> void:
    _transform_map()
    draw_rect(Rect2(Vector2.ZERO,size),Color("#253c39"))
    var pixels := PackedVector2Array()
    for p in lines:pixels.append(_screen(p))
    if pixels.size()>=2:draw_multiline(pixels,Color("#a7b2a5"),1.0,true)
    if route.size()>1:
        var path := PackedVector2Array()
        for p in route:path.append(_screen(p))
        draw_polyline(path,Color("#e9c45f"),3.5,true)
        draw_circle(path[-1],5,Color("#e9c45f"))
    var font:=ThemeDB.fallback_font
    var center:=_screen(Vector2.ZERO)
    draw_circle(center,5,Color("#e9c45f"))
    draw_string(font,center+Vector2(9,-9),"Centro",HORIZONTAL_ALIGNMENT_LEFT,-1,14,Color("#f4e4b8"))
    for item in landmarks:
        var p: Array=item["point"]
        var at:=_screen(Vector2(float(p[0]),float(p[1])))
        if at.distance_to(_screen(player))<130.0 or str(item["name"])=="Piazza Ducale":
            draw_circle(at,3,Color("#f0dcb7"))
            draw_string(font,at+Vector2(5,-6),str(item["name"]),HORIZONTAL_ALIGNMENT_LEFT,-1,11,Color("#f0dcb7"))
    if not district.is_empty():
        var at:=_screen(Vector2(float(district.get("x",0)),float(district.get("z",0))))
        draw_circle(at,5,Color("#e5a77e"))
        draw_string(font,at+Vector2(9,18),str(district.get("label","")),HORIZONTAL_ALIGNMENT_LEFT,-1,13,Color("#f5d5b9"))
    draw_circle(_screen(player),6,Color("#6bd4f0"))
    draw_arc(_screen(player),8,0,TAU,24,Color.WHITE,1.2,true)
    var facing:=Vector2(-sin(heading),-cos(heading))
    draw_line(_screen(player),_screen(player)+facing*16,Color.WHITE,2.0,true)
    draw_string(font,_screen(player)+Vector2(12,-12),"You / Tu",HORIZONTAL_ALIGNMENT_LEFT,-1,14,Color("#6bd4f0"))
    var latitude:=origin.x-player.y/111132.0
    var longitude:=origin.y+player.x/(111320.0*cos(deg_to_rad(origin.x)))
    draw_string(font,Vector2(12,23),"VIGEVANO · %.6f, %.6f · click a street for a walking route" % [latitude,longitude],HORIZONTAL_ALIGNMENT_LEFT,-1,16,Color.WHITE)
    draw_string(font,Vector2(12,size.y-12),"M / Esc: close · © OpenStreetMap contributors",HORIZONTAL_ALIGNMENT_LEFT,-1,12,Color.WHITE)

func _gui_input(event: InputEvent) -> void:
    if event is InputEventMouseButton and event.pressed and event.button_index==MOUSE_BUTTON_LEFT:
        _transform_map()
        destination_selected.emit((event.position-offset)/scale_factor)
        accept_event()

extends Control
## Stylized forearm preview, not a 3D body texture.
var design: String=""
const INK=Color("#30333a")
static func design_id(label: String) -> String:
    var names={"Broken chain":"BROKEN_CHAIN","Days remembered":"TALLY","Closed gate":"CLOSED_GATE","Leaf":"LEAF","Wave":"WAVE","Star":"STAR"}
    return str(names.get(label.split(" / ")[0],""))

func configure(id: String) -> void:
    design=id
    custom_minimum_size=Vector2(136,82)
    queue_redraw()

func _draw() -> void:
    var center:=size*0.5
    draw_colored_polygon(PackedVector2Array([center+Vector2(-62,-24),center+Vector2(36,-17),center+Vector2(62,-12),center+Vector2(62,12),center+Vector2(36,17),center+Vector2(-62,24)]),Color("#c89e7d"))
    match design:
        "BROKEN_CHAIN":
            for offset in [-13.0,13.0]:
                draw_arc(center+Vector2(offset,0),9,0.65 if offset<0 else -2.49,5.65 if offset<0 else 2.51,24,INK,3,true)
            draw_line(center+Vector2(-3,-13),center+Vector2(1,-19),INK,2,true)
            draw_line(center+Vector2(3,12),center+Vector2(-1,18),INK,2,true)
        "TALLY":
            for x in [-12.0,-4.0,4.0,12.0]:
                draw_line(center+Vector2(x,-13),center+Vector2(x,13),INK,2.7,true)
            draw_line(center+Vector2(-18,9),center+Vector2(18,-9),INK,3,true)
        "CLOSED_GATE":
            draw_rect(Rect2(center-Vector2(17,15),Vector2(34,30)),INK,false,2.5)
            for x in [-9.0,0.0,9.0]:
                draw_line(center+Vector2(x,-15),center+Vector2(x,15),INK,2,true)
            draw_line(center+Vector2(-17,0),center+Vector2(17,0),INK,2,true)
        "LEAF":
            draw_arc(center+Vector2(-3,6),19,-1.25,0.6,24,INK,2,true)
            draw_arc(center+Vector2(3,-6),19,1.9,3.75,24,INK,2,true)
            draw_line(center+Vector2(-15,13),center+Vector2(15,-13),INK,2,true)
        "WAVE":
            var points:=PackedVector2Array()
            for i in range(41):
                points.append(center+Vector2(i-20,sin(i*0.16)*9))
            draw_polyline(points,INK,3,true)
        "STAR":
            var points:=PackedVector2Array()
            for i in range(11):
                var angle:=-PI/2+i*PI/5
                points.append(center+Vector2(cos(angle),sin(angle))*(17.0 if i%2==0 else 7.0))
            draw_polyline(points,INK,2.5,true)
        _:
            draw_circle(center,3,INK)

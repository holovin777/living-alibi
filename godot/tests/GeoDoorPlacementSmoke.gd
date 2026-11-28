extends SceneTree
func _initialize() -> void:
    var placement=preload("res://scripts/GeoDoorPlacement.gd")
    var building={"points":[[0,0],[9,0],[9,8],[0,8]],"height":6.4,"kind":"house"}
    var door: Dictionary=placement.door(building)
    if door.is_empty() or not door["spawn"].is_equal_approx(Vector2(4.5,-1.6)):
        push_error("Facade door orientation mismatch");quit(1);return
    var nearby: Array[Vector2]=[Vector2(4.5,-2)]
    if placement.clear_of_vehicles(door["spawn"],nearby):
        push_error("Spawn overlaps parked car");quit(1);return
    if placement.candidates([building],Vector2(200,200)).size()!=0:
        push_error("Remote door selected");quit(1);return
    var normal: Array[Vector2]=placement.fallback_candidates(Vector2.ZERO,false)
    var exit_points: Array[Vector2]=placement.fallback_candidates(Vector2.ZERO,true)
    if normal.size()!=321 or exit_points.size()!=320 or normal[0]!=Vector2.ZERO or exit_points[0]==Vector2.ZERO:
        push_error("Typed spawn candidates failed");quit(1);return
    print("GeoDoorPlacementSmoke: ALL CHECKS PASSED")
    quit(0)

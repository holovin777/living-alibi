extends SceneTree
const Terrain=preload("res://scripts/GeoTerrain.gd")

func _initialize() -> void:
    var terrain=Terrain.new()
    if terrain.height_at(Vector2(1,1))!=0.0:
        push_error("Empty terrain must remain flat");quit(1);return
    var patch=[[[0,0,0],[10,0,0],[10,5,10]],[[0,0,0],[10,5,10],[0,5,10]]]
    if not terrain.configure(patch) or terrain.collision_vertices().size()!=12:
        push_error("Terrain ramp rejected");quit(1);return
    for x in [0.0,2.0,5.0,10.0]:
        for z in [0.0,2.0,5.0,10.0]:
            if not is_equal_approx(terrain.height_at(Vector2(x,z)),z*.5):
                push_error("Terrain height differs from ramp collision");quit(1);return
    if terrain.point_at(Vector2(5,6),1.05).distance_to(Vector3(5,4.05,6))>.0001 or terrain.height_at(Vector2(20,20))!=0.0:
        push_error("Spawn position or flat fallback incorrect");quit(1);return
    if terrain.configure([[[0,0,0],[1,0,0],[0,9,1]]]) or terrain.height_at(Vector2(5,6))!=0:
        push_error("Steep invalid terrain must fail closed");quit(1);return
    print("GeoTerrainSmoke: ALL CHECKS PASSED")
    quit(0)

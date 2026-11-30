extends SceneTree
const Stairs=preload("res://scripts/GeoCastleStairs.gd")

func _initialize() -> void:
    var g:=Stairs.flight(Vector3.ZERO,Vector3(0,7,15),3.4,42)
    if g.is_empty() or g["visual"].size()!=42*24 or g["collision"].size()!=12:
        push_error("Castle staircase geometry missing");quit(1);return
    if not Stairs.flight(Vector3.ZERO,Vector3(0,7,2),3.4,42).is_empty():
        push_error("Unsafe staircase slope accepted");quit(1);return
    var top:=0.0
    for v in g["visual"]:top=maxf(top,v.y)
    if not is_equal_approx(top,7.0):
        push_error("Stair height mismatch");quit(1);return
    var world:=Node3D.new()
    root.add_child(world)
    var body:=Stairs.make(world,g)
    if body==null or not body.get_child(1) is CollisionShape3D:
        push_error("Stair collision missing");quit(1);return
    call_deferred("_walk",world)

func _walk(world: Node3D) -> void:
    var walker:=CharacterBody3D.new()
    walker.floor_snap_length=.35
    var capsule:=CapsuleShape3D.new()
    capsule.radius=.34
    capsule.height=1.8
    var collider:=CollisionShape3D.new()
    collider.shape=capsule
    walker.add_child(collider)
    walker.position=Vector3(0,1.65,1.2)
    world.add_child(walker)
    for i in range(420):
        await physics_frame
        walker.velocity=Vector3(0,walker.velocity.y-9.8/60.0,2.5)
        walker.move_and_slide()
        if walker.position.z>=13.5:break
    if walker.position.z<13.4 or walker.position.y<6.6:
        push_error("Character could not walk up castle stair collision: "+str(walker.position));quit(1);return
    for i in range(420):
        await physics_frame
        walker.velocity=Vector3(0,walker.velocity.y-9.8/60.0,-2.5)
        walker.move_and_slide()
        if walker.position.z<=1.5:break
    if walker.position.z>1.6 or walker.position.y>2.3:
        push_error("Character could not descend castle stair collision: "+str(walker.position));quit(1);return
    print("GeoCastleStairsSmoke: ALL CHECKS PASSED")
    quit(0)

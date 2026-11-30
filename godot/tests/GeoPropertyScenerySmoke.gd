extends SceneTree
const Scenery=preload("res://scripts/GeoPropertyScenery.gd")
func _initialize() -> void:
    _check.call_deferred()
func _check() -> void:
    var scenery=Scenery.new()
    root.add_child(scenery)
    var city={"chunks":{"0,0":{"buildings":[{"points":[[-2,-2],[2,-2],[2,2],[-2,2]]}],"roads":[]}}}
    scenery.configure(city)
    if Scenery.clear_at(city,Vector2.ZERO,1.0) or not Scenery.clear_at(city,Vector2(20,0),1.0):
        push_error("Plot clearance failure")
        quit(1)
        return
    var yard={"anchor":{"x":0,"z":0},"garden":{"planted":true,"growth":2,"required":3,"greenhouse":true},"hens":{"coop":true,"hens":3},"orchard":{"plants":[{"planted":true,"age":5,"fruit":2}]}}
    var site={"anchor":{"x":100,"z":0},"stage":1,"active":true}
    scenery.sync({"yard":yard,"site":site})
    if scenery.hens.size()!=3 or scenery.models.size()!=2:
        push_error("Property visuals missing")
        quit(1)
        return
    var old=scenery.models["site"]
    site["stage"]=3
    scenery.sync({"yard":yard,"site":site})
    if old==scenery.models["site"]:
        push_error("Construction did not update")
        quit(1)
        return
    scenery.animate(0.5)
    scenery.sync({})
    if not scenery.models.is_empty() or not scenery.hens.is_empty():
        push_error("Property visuals not removed")
        quit(1)
        return
    # A whole plot must fit inside the imported geographic envelope.
    var bounded={"origin":[0.0,0.0],"bounds":[-0.001,-0.001,0.001,0.001],"chunks":{}}
    if not Scenery.clear_at(bounded,Vector2(100,0),5.0) or Scenery.clear_at(bounded,Vector2(110,0),5.0) or Scenery.clear_at(bounded,Vector2(0,-115),1.0):
        push_error("Geographic map envelope not enforced")
        quit(1)
        return
    # Seeing the construction site first must not allow a later garden
    # to overlap the reserved site, even after its mesh is unloaded.
    var reverse=Scenery.new()
    root.add_child(reverse)
    reverse.configure(bounded)
    var near_site={"anchor":{"x":-11,"z":0},"stage":1,"active":true}
    reverse.sync({"site":near_site})
    var site_center: Vector3=reverse.models["site"].position
    reverse.sync({})
    reverse.sync({"yard":yard,"site":near_site})
    if reverse.models.size()!=2 or reverse.models["yard"].position.distance_to(site_center)<11.0 or reverse.models["site"].position!=site_center:
        push_error("Reserved plots overlap or move after reload")
        quit(1)
        return
    # B1 ramp profile, stable model identity, real NPC bay and gate animation.
    var parking={"id":"NORTH_RESIDENCES","x":100.0,"z":200.0,"physical":true,"capacity":6,"occupied":2,"mySlot":2,"daysLeft":6,"gatePermit":true,"npcSlots":[1],"parkedNpcSlots":[1]}
    scenery.sync({"parkingSites":[parking]})
    var b1=scenery.models["parking:NORTH_RESIDENCES"]
    if scenery.parking_holes().size()!=1 or not is_equal_approx(scenery.parking_height(Vector2(100,205)),0.0) or not is_equal_approx(scenery.parking_height(Vector2(100,197)),-1.6) or not is_equal_approx(scenery.parking_height(Vector2(100,180)),-3.2):
        push_error("Physical parking ramp height or ground hole is incorrect")
        quit(1)
        return
    if b1.bays.size()!=6 or not b1.parked.has(1):
        push_error("B1 bays or parked NPC vehicle missing")
        quit(1)
        return
    scenery.animate(.6,Vector3(100,1.05,205),true)
    if b1.gate_progress<.99:
        push_error("Authorized vehicle gate did not open")
        quit(1)
        return
    parking["gatePermit"]=false
    parking["parkedNpcSlots"]=[]
    scenery.sync({"parkingSites":[parking]})
    scenery.animate(.6,Vector3(100,1.05,205),true)
    if scenery.models["parking:NORTH_RESIDENCES"]!=b1 or b1.gate_progress>.01 or not b1.parked.is_empty():
        push_error("B1 state did not update in place")
        quit(1)
        return
    scenery.sync({})
    print("GeoPropertyScenerySmoke: ALL CHECKS PASSED")
    quit(0)

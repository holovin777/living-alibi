extends SceneTree

func _initialize() -> void:
    call_deferred("_check")

func _check() -> void:
    var menu=preload("res://scripts/GeoGameMenu.gd").new()
    root.add_child(menu)
    var sound=preload("res://scripts/TownAudio.gd").new()
    root.add_child(sound)
    if menu.visible or menu.volume==null or sound.steps==null:
        push_error("Geographic presentation failed to initialize");quit(1);return
    menu._set_volume(0,false)
    if not AudioServer.is_bus_mute(AudioServer.get_bus_index("Master")):
        push_error("Volume mute failed");quit(1);return
    menu._set_volume(100,false)
    sound.footstep(1.0,"wood",false,true,true)
    if sound.steps.stream==null:
        push_error("Footstep stream not selected");quit(1);return
    sound.play_effect("door")
    if sound.effects.stream==null:
        push_error("Door sound missing");quit(1);return
    var seats=preload("res://scripts/GeoCafeSeats.gd")
    var tables=[{"id":"cafe-table","point":[10,20]}]
    var chair=seats.nearest(tables,Vector2(8.55,20),[])
    if chair.is_empty() or chair["chair"].distance_to(Vector2(9.36,20))>.001:
        push_error("Terrace chair selection incorrect");quit(1);return
    var occupied=[{"pose":"TERRACE_SIT","x":9.36,"z":20}]
    if not seats.nearest(tables,Vector2(8.55,20),occupied).is_empty():
        push_error("Occupied terrace chair offered");quit(1);return
    if not seats.nearest(tables,Vector2(0,0),[]).is_empty():
        push_error("Distant terrace chair offered");quit(1);return
    if seats.allowed({"weather":{"raining":true}},600) or seats.allowed({},1260) or not seats.allowed({},600):
        push_error("Terrace opening/weather restrictions failed");quit(1);return
    print("GeoPresentationSmoke: ALL CHECKS PASSED")
    quit(0)

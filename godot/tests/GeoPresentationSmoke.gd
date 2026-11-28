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
    print("GeoPresentationSmoke: ALL CHECKS PASSED")
    quit(0)

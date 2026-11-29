extends SceneTree
const Room=preload("res://scripts/GeoInterior.gd")
func _initialize() -> void:
    _check.call_deferred()
func _check() -> void:
    for kind in ["MARKET","BAKERY","CAFE","SCHOOL","CLINIC","WORKSHOP","LIBRARY","OFFICE","FACTORY","HOME","CUSTODY","PRISON_CELL","PRISON_YARD"]:
        var room=Room.new()
        root.add_child(room)
        room.build({"id":kind,"label":kind,"x":10.0,"z":20.0})
        if room.get_child_count()<12 or room.position!=Vector3(10,150,20):
            push_error("Interior build failed: "+kind)
            quit(1)
            return
        if kind in ["CUSTODY","PRISON_CELL"]:
            var bars:=0
            for child in room.get_children():
                if child is StaticBody3D and is_equal_approx(child.position.z,2.65):bars+=1
            if bars<21:
                push_error("Cell front must have solid bars");quit(1);return
        if kind=="HOME":
            if not is_instance_valid(room.get_node_or_null("KitchenTap")) or not Room.near_tap(Vector2(2.2,-4.7)) or Room.near_tap(Vector2(0,5.6)):
                push_error("Kitchen tap or interaction reach missing");quit(1);return
            for fixture in Room.HOME_POINTS:
                if Room.home_fixture(Room.HOME_POINTS[fixture])!=fixture:
                    push_error("Home fixture unreachable: "+fixture);quit(1);return
            if Room.action_fixture("rebirth-home-tap")!="tap" or Room.action_fixture("local-grocery-cook-soup")!="meal" or Room.action_fixture("rebirth-home-exit")!="exit":
                push_error("Home action routing missing");quit(1);return
            if room.home_lights.size()!=2:
                push_error("Missing domestic lights");quit(1);return
            room.toggle_home_lights()
            if room.lights_on or room.home_lights[0].visible:
                push_error("Switch failed to turn lights off");quit(1);return
            room.toggle_home_lights()
            if not room.lights_on or not room.home_lights[0].visible:
                push_error("Switch failed to turn lights on");quit(1);return
            room.set_fridge_open(true)
            room._process(.6)
            if room.fridge_door.rotation.y<.9:
                push_error("Fridge did not open");quit(1);return
            room.set_fridge_open(false)
            room._process(.6)
            if absf(room.fridge_door.rotation.y)>.01:
                push_error("Fridge did not close");quit(1);return
            room.animate_home_action("meal")
            if not room.stove_glow.visible:
                push_error("Stove did not activate");quit(1);return
            room._process(7.0)
            if room.stove_glow.visible:
                push_error("Stove stayed active");quit(1);return
            room.animate_home_action("tap")
            if not room.tap_stream.visible:
                push_error("Tap effect missing");quit(1);return
            room._process(4.0)
            if room.tap_stream.visible:
                push_error("Tap effect never stops");quit(1);return
        if kind=="OFFICE":
            room.update_work_board({"projects":[{"title":"Water control","phase":"DEPLOYED"}]})
            if not is_instance_valid(room.task_board) or not room.task_board.text.contains("DEPLOYED"):
                push_error("Office project board not updated")
                quit(1)
                return
        root.remove_child(room)
        room.queue_free()
    var family_room=Room.new()
    root.add_child(family_room)
    family_room.build({"id":"HOME","x":10.0,"z":20.0,"familyScene":{"careHome":true,"children":4,"birthday":true,"holiday":"Christmas"}})
    if family_room.family_decor.get_child_count()<15:
        push_error("Care home or holiday decor missing");quit(1);return
    var old_decor: Node3D=family_room.family_decor
    family_room.sync_family_decor({"careHome":true,"children":4,"birthday":true,"holiday":"Christmas"})
    if family_room.family_decor!=old_decor:
        push_error("Stable family scene rebuilt unnecessarily");quit(1);return
    family_room.sync_family_decor({"careHome":false,"children":0,"birthday":false,"holiday":""})
    if family_room.family_decor.get_child_count()!=0:
        push_error("Expired holiday decorations remain");quit(1);return
    family_room.queue_free()
    print("GeoInteriorSmoke: ALL CHECKS PASSED")
    quit(0)

extends SceneTree

func _initialize() -> void:
    call_deferred("_check")

func _check() -> void:
    var fx=preload("res://scripts/GeoVehicleEffects.gd").new()
    root.add_child(fx)
    fx.configure("CAR")
    fx.update_effects(true,false,false,0,100)
    if fx.lamps["frontL"].emission_energy_multiplier<=0 or fx.smoke.emitting:
        push_error("Healthy vehicle lights or smoke state incorrect");quit(1);return
    fx.update_effects(false,true,true,0,20)
    if fx.lamps["frontL"].emission_energy_multiplier!=0 or fx.lamps["rearR"].emission_energy_multiplier<2 or fx.lamps["reverseL"].emission_energy_multiplier<=0 or not fx.smoke.emitting:
        push_error("Brake, reverse or engine damage effects incorrect");quit(1);return
    fx.update_effects(false,false,false,0,20,false)
    if fx.smoke.emitting or fx.lamps["rearR"].emission_energy_multiplier!=0:
        push_error("Inactive vehicle effects were not cleared");quit(1);return
    fx.update_effects(false,false,false,0,10)
    if not fx.flames.emitting or not fx.fire_light.visible or fx.blast_count!=0:
        push_error("Critical condition should start a fire without a blast");quit(1);return
    fx.update_effects(false,false,false,0,0)
    fx.update_effects(false,false,false,0,0)
    if fx.blast_count!=1 or fx.flash_remaining<=0.0:
        push_error("Destruction blast must happen once per transition");quit(1);return
    fx.update_effects(false,false,false,0,0,false)
    fx.update_effects(false,false,false,0,0)
    if fx.blast_count!=1 or not fx.flames.emitting:
        push_error("Reloaded wreck replayed the blast");quit(1);return
    fx.update_effects(false,false,false,0,100)
    if fx.flames.emitting or fx.fire_light.visible or fx.smoke.emitting:
        push_error("Repair did not clear fire effects");quit(1);return
    fx.update_effects(false,false,false,0,0)
    if fx.blast_count!=2:
        push_error("New destruction after repair did not trigger blast");quit(1);return
    var cockpit=preload("res://scripts/GeoCockpit.gd").new()
    root.add_child(cockpit)
    cockpit.update_signals(true,0,20)
    if not cockpit.signal_display.text.contains("LIGHT") or not cockpit.signal_display.text.contains("ENGINE"):
        push_error("Cockpit warning missing");quit(1);return
    if not cockpit.windshield_cracks.visible:
        push_error("Damaged windshield missing");quit(1);return
    cockpit.update_signals(false,0,100)
    if cockpit.windshield_cracks.visible:
        push_error("Repaired windshield still cracked");quit(1);return
    fx.update_parts({"front":40,"tires":2})
    if not fx.damage_meshes["front"].visible or fx.damage_meshes["rear"].visible or not fx.tire_meshes[1].visible:
        push_error("Independent damage markers missing");quit(1);return
    cockpit.update_parts({"tires":2,"glass":20})
    if not cockpit.tire_display.text.contains("FR") or not cockpit.windshield_cracks.visible:
        push_error("Component warning missing");quit(1);return
    fx.update_parts({})
    if fx.damage_meshes["front"].visible or fx.tire_meshes[1].visible:
        push_error("Repair did not clear component markers");quit(1);return
    cockpit.update_door(1.0,1.0)
    if absf(cockpit.driver_door.rotation.y)<1.0:
        push_error("Driver door did not open");quit(1);return
    cockpit.update_door(0.0,1.0)
    if absf(cockpit.driver_door.rotation.y)>0.001:
        push_error("Driver door did not close");quit(1);return
    var sound: AudioStreamWAV=fx._horn_sound()
    if sound.data.size()!=11200:
        push_error("Horn audio missing");quit(1);return
    quit(0)

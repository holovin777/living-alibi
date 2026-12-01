extends Node3D
## Independent geographic preview. Does not modify the Java save.
var city: Dictionary = {}
var chunks: Dictionary = {}
# Only fully built chunks are published to the active collision neighborhood.
var pending_chunks: Dictionary={}
const STREAM_SLICE_USEC=4000
var chunk_size := 128.0
var loaded_cell := Vector2i(999999,999999)
var walker: CharacterBody3D
var head: Node3D
var hud: Label
var wall_material: StandardMaterial3D
var roof_material: StandardMaterial3D
var flat_roof_material: StandardMaterial3D
const Textures=preload("res://scripts/TownVisuals.gd")
var surface_textures: Dictionary={}
var relief_textures: Dictionary={}
var road_wetness:=0.0
var weather_visual_msec: int=0
const Architecture=preload("res://scripts/GeoArchitecture.gd")
const Landscape=preload("res://scripts/GeoLandscape.gd")
const Terrain=preload("res://scripts/GeoTerrain.gd")
var terrain=Terrain.new()
var land_materials: Dictionary={}
var land_records: Dictionary={}
var castle_precinct:=PackedVector2Array()
var detail_materials: Dictionary={}
var daylight: DirectionalLight3D
var sky_environment: Environment
var sky_material: ShaderMaterial
var cloud_cover:=.18
var fog_strength:=.0012
var mountain_horizon: Node3D
const Signals=preload("res://scripts/GeoSignals.gd")
var last_signal_second: int=-1
var headlamps: Array[SpotLight3D]=[]
const VehicleEffects=preload("res://scripts/GeoVehicleEffects.gd")
const RollingModels=preload("res://scripts/VehicleModels.gd")
var driving_effects
var headlight_mode: int=0
var drive_indicator: int=0
var automatic_lights: bool=false
const WeatherVisual=preload("res://scripts/GeoWeather.gd")
var precipitation: Node3D
var lamp_pool: Array[OmniLight3D]=[]
const ACTIVE_LAMPS=8
var road_material: Material
var rail_material: StandardMaterial3D
var ready_to_walk := false
var game_menu: Control
var town_audio: Node3D
var audio_timer:=0.0
var audio_car: Variant=null
var audio_crowd: Variant=null
const TownSound=preload("res://scripts/TownAudio.gd")
const GameMenu=preload("res://scripts/GeoGameMenu.gd")
const RoadGraph=preload("res://scripts/GeoRoadGraph.gd")
const CityMap=preload("res://scripts/GeoCityMap.gd")
var roads=RoadGraph.new()
var city_map: Control
var minimap: Control
var minimap_enabled:=true
var map_route_origin:=Vector2(INF,INF)
var map_timer:=0.0
var route_status := ""
var street_timer := 0.0
var street_name := ""
var movement_notice := ""
var movement_block_logged := ""
var blocked_seconds:=0.0
const Movement=preload("res://scripts/GeoMovement.gd")
var route_destination := Vector2.ZERO
var has_destination := false
const Traffic=preload("res://scripts/GeoTraffic.gd")
var traffic: Node3D
const Residents=preload("res://scripts/GeoResidents.gd")
var residents: Node3D
var chat: PanelContainer
var status_hud: Control
const StatusHUD=preload("res://scripts/GeoHUD.gd")
const Dialogue=preload("res://scripts/GeoDialogue.gd")
var chat_target:=""
var shared_mode:=false
var district_sign: Label3D
var entrance_signs: Dictionary={}
var service_boards: Dictionary={}
var service_landmarks_key:=0
var actions_panel: PanelContainer
const PhonePanel=preload("res://scripts/GeoPhone.gd")
const WorkPanel=preload("res://scripts/GeoWorkPanel.gd")
const PropertyPanel=preload("res://scripts/GeoPropertyPanel.gd")
const PropertyScenery=preload("res://scripts/GeoPropertyScenery.gd")
var property_scenery: Node3D
var ground_visual: MeshInstance3D
var ground_shape: CollisionShape3D
var ground_extent:=Vector2(2500,2500)
var ground_material: StandardMaterial3D
var parking_ground: Node3D
var parking_ground_key: int=0
var parking_holes_cache: Array[Rect2]=[]
const FireVisual=preload("res://scripts/GeoFireVisual.gd")
var fire_visual: Node3D
var phone_panel: PanelContainer
var action_list: VBoxContainer
var owned_car: Node3D
var parked_bike: Node3D
var civilian_car: Node3D
var reserve_bus: Node3D
var reserve_truck: Node3D
var reserve_scooter: Node3D
var reserve_motorcycle: Node3D
var own_scooter: Node3D
var own_motorcycle: Node3D
var rider_body: Node3D
var rider_speed: Label3D
var driving_light: String=""
var driving_bus:=false
var driving_truck:=false
var civilian_id:=""
var patrol_models: Dictionary={}
var patrol_goals: Dictionary={}
var commute_models: Dictionary={}
var commute_goals: Dictionary={}
var pending_occupied_car: String=""
const CommuteMotion=preload("res://scripts/GeoCommuteMotion.gd")
var commute_motion: Dictionary={}
var commute_signal_points: Dictionary={}
const Cockpit=preload("res://scripts/GeoCockpit.gd")
var driving_body: Node3D
var drive_speed:=0.0
var server_drive_speed:=0.0
var drive_audio: Node
const DriveSound=preload("res://scripts/DriveAudio.gd")
var drive_heading:=0.0
var drive_goal:=Vector3.ZERO
var driving:=false
var drive_timer:=0.0
var drive_blend:=1.0
var drive_blend_seconds:=0.12
var drive_blend_start:=Vector3.ZERO
var drive_blend_yaw:=0.0
var drive_last_pose_msec:=0
var drive_exit_pending:=false
var drive_door_wait: float=0.0
var drive_entry_animation: float=0.0
var drive_heave: float=0.0
var drive_heave_target: float=0.0
var drive_roll:=0.0
var drive_pitch:=0.0
var drive_steering:=0.0
var requested_turn:=0
var impact_flash:=0.0
var pedestrian_fall: float=0.0
var background_music
var impact_overlay: ColorRect
const InteriorScene=preload("res://scripts/GeoInterior.gd")
var interior_node: Node3D
var home_hands: Node3D
var fridge_panel_open: bool=false
var rest_overlay: ColorRect
var rest_visual_timer: float=0.0
const CafeSeats=preload("res://scripts/GeoCafeSeats.gd")
var terrace_seat: Dictionary={}
var seated: bool=false
var seat_camera_offset:=Vector3.ZERO
var saved_head_position:=Vector3.ZERO
var room: Dictionary={}
var room_exit:=Vector2.ZERO
var safe_spawn_pending:=false
var leaving_building:=false
var exterior_doors: Dictionary={}
var home_door_key: String=""
var home_door: Dictionary={}
var home_sign: Node3D
var home_sign_label: Label3D
const DoorPlacement=preload("res://scripts/GeoDoorPlacement.gd")
var safe_spawn_origin:=Vector2.ZERO
var linked_age:=-1
var auto_birth_attempted:=false
var prologue_timer:=0.0

const GeoLang=preload("res://scripts/GeoLanguage.gd")
const FamilyScenery=preload("res://scripts/GeoFamilyScenery.gd")
var square_festival: Node3D
var square_festival_key: String=""

var body_view: Node3D
var inspecting_body:=false

func _ready() -> void:
    GeoLang.Settings.install()
    GeoLang.Settings.select_locale(GeoLang.Settings.saved_locale(),false)
    var map_path := ProjectSettings.globalize_path("res://../data/vigevano-wide.json")
    for arg in OS.get_cmdline_user_args():
        if arg.begins_with("--city-map="):map_path=arg.trim_prefix("--city-map=")
    var canvas := CanvasLayer.new()
    add_child(canvas)
    hud=Label.new()
    hud.position=Vector2(12,12)
    canvas.add_child(hud)
    var credit := Label.new()
    credit.text="© OpenStreetMap contributors · openstreetmap.org/copyright"
    credit.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_LEFT)
    credit.position.y=-30
    canvas.add_child(credit)
    if not FileAccess.file_exists(map_path):
        hud.text="Map missing. Run bash play.sh to import the full city map."
        return
    var parsed = JSON.parse_string(FileAccess.get_file_as_string(map_path))
    if not parsed is Dictionary or int(parsed.get("schema",0))!=2 or not parsed.get("chunks") is Dictionary:
        hud.text="Invalid geographic map. Re-run the importer."
        return
    city=parsed
    castle_precinct=Landscape.polygon(city.get("castle_precinct",[]))
    if "--experimental-terrain" in OS.get_cmdline_user_args():
        var surface: Variant=city.get("experimental_terrain",[])
        if not surface is Array or not terrain.configure(surface):
            push_warning("Invalid experimental terrain; keeping flat ground")
    property_scenery=PropertyScenery.new()
    add_child(property_scenery)
    property_scenery.configure(city)
    roads.build(city.get("graph",{}))
    traffic=Traffic.new()
    add_child(traffic)
    traffic.configure(city.get("graph",{}))
    var graph: Dictionary=city.get("graph",{})
    for raw_id in graph.get("signals",{}):
        if not graph.get("nodes",{}).has(raw_id):continue
        var at: Array=graph["nodes"][raw_id]
        commute_signal_points[CommuteMotion.point_key(Vector2(float(at[0]),float(at[1])))]=int(graph["signals"][raw_id])
    residents=Residents.new()
    add_child(residents)
    shared_mode="--geo-world" in OS.get_cmdline_user_args()
    residents.configure(traffic,shared_mode)
    residents.navigation_graph=roads
    residents.terrain=terrain
    residents.pedestrian_hit.connect(_pedestrian_hit)
    traffic.set_java_population(shared_mode)
    residents.first_snapshot.connect(_sync_spawn)
    residents.interior_changed.connect(_change_interior)
    residents.home_action_completed.connect(_home_action_completed)
    district_sign=Label3D.new()
    district_sign.billboard=BaseMaterial3D.BILLBOARD_ENABLED
    district_sign.font_size=42
    district_sign.pixel_size=0.012
    district_sign.modulate=Color("#f2d38a")
    district_sign.hide()
    add_child(district_sign)
    status_hud=StatusHUD.new()
    canvas.add_child(status_hud)
    hud.hide()
    chat=Dialogue.new()
    canvas.add_child(chat)
    chat.text_submitted.connect(_send_chat)
    chat.closed.connect(_close_dialogue)
    residents.dialogue_reply.connect(_dialogue_reply)
    actions_panel=PanelContainer.new()
    canvas.add_child(actions_panel)
    actions_panel.position=Vector2(310,28)
    actions_panel.custom_minimum_size=Vector2(460,0)
    var action_style:=StyleBoxFlat.new()
    action_style.bg_color=Color(0.07,0.12,0.15,0.95)
    action_style.set_corner_radius_all(10)
    action_style.content_margin_left=12
    action_style.content_margin_right=12
    action_style.content_margin_top=12
    action_style.content_margin_bottom=12
    actions_panel.add_theme_stylebox_override("panel",action_style)
    var action_scroll:=ScrollContainer.new()
    action_scroll.custom_minimum_size=Vector2(460,minf(560,get_viewport().get_visible_rect().size.y*0.55))
    actions_panel.add_child(action_scroll)
    action_list=VBoxContainer.new()
    action_list.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    action_list.add_theme_constant_override("separation",7)
    action_scroll.add_child(action_list)
    actions_panel.hide()
    phone_panel=PhonePanel.new()
    canvas.add_child(phone_panel)
    phone_panel.set_anchors_and_offsets_preset(Control.PRESET_CENTER_RIGHT)
    phone_panel.position=Vector2(maxf(12,get_viewport().get_visible_rect().size.x-350),65)
    phone_panel.requested_action.connect(_phone_action)
    phone_panel.destination_selected.connect(_phone_route)
    phone_panel.closed.connect(_close_phone)
    owned_car=traffic._car()
    add_child(owned_car)
    owned_car.hide()
    civilian_car=traffic._car()
    add_child(civilian_car)
    civilian_car.hide()
    reserve_bus=traffic._bus()
    add_child(reserve_bus)
    reserve_bus.hide()
    if is_instance_valid(reserve_truck):reserve_truck.hide()
    if is_instance_valid(reserve_scooter):reserve_scooter.hide()
    if is_instance_valid(reserve_motorcycle):reserve_motorcycle.hide()
    if is_instance_valid(own_scooter):own_scooter.hide()
    if is_instance_valid(own_motorcycle):own_motorcycle.hide()
    reserve_truck=traffic._truck()
    add_child(reserve_truck)
    reserve_truck.hide()
    reserve_scooter=traffic._two_wheeler(true)
    reserve_motorcycle=traffic._two_wheeler(false)
    own_scooter=traffic._two_wheeler(true)
    own_motorcycle=traffic._two_wheeler(false)
    for vehicle in [reserve_scooter,reserve_motorcycle,own_scooter,own_motorcycle]:
        add_child(vehicle)
        vehicle.hide()
    rider_body=Node3D.new()
    add_child(rider_body)
    rider_body.hide()
    drive_audio=DriveSound.new()
    add_child(drive_audio)
    town_audio=TownSound.new()
    add_child(town_audio)
    background_music=preload("res://scripts/GeoBackgroundMusic.gd").new()
    add_child(background_music)
    driving_body=Cockpit.new()
    add_child(driving_body)
    driving_body.hide()
    driving_effects=VehicleEffects.new()
    driving_body.add_child(driving_effects)
    driving_effects.configure("CAR",true)
    for side in [-1.0,1.0]:
        var beam:=SpotLight3D.new()
        beam.position=Vector3(float(side)*0.62,0.72,-1.65)
        beam.rotation_degrees.x=-5.0
        beam.light_color=Color("#fff1d5")
        beam.light_energy=2.4
        beam.spot_range=38.0
        beam.spot_angle=25.0
        beam.shadow_enabled=false
        beam.hide()
        driving_body.add_child(beam)
        headlamps.append(beam)
    impact_overlay=ColorRect.new()
    canvas.add_child(impact_overlay)
    impact_overlay.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    impact_overlay.mouse_filter=Control.MOUSE_FILTER_IGNORE
    impact_overlay.color=Color(0.8,0.15,0.05,0)
    rest_overlay=ColorRect.new()
    canvas.add_child(rest_overlay)
    rest_overlay.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    rest_overlay.mouse_filter=Control.MOUSE_FILTER_IGNORE
    rest_overlay.color=Color(0,0,0,0)
    residents.drive_pose.connect(_drive_pose)
    parked_bike=Node3D.new()
    add_child(parked_bike)
    _build_bicycle_marker(parked_bike)
    parked_bike.hide()
    city_map=CityMap.new()
    canvas.add_child(city_map)
    city_map.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    city_map.offset_left=16
    city_map.offset_top=65
    city_map.offset_right=-16
    city_map.offset_bottom=-42
    city_map.configure(city.get("graph",{}),city)
    var origin: Array=city.get("origin",[45.3173,8.8579])
    city_map.origin=Vector2(float(origin[0]),float(origin[1]))
    city_map.landmarks=city.get("landmarks",[])
    city_map.destination_selected.connect(_select_destination)
    city_map.hide()
    minimap=CityMap.new()
    minimap.mini=true
    canvas.add_child(minimap)
    minimap.set_anchors_and_offsets_preset(Control.PRESET_TOP_RIGHT)
    minimap.offset_left=-244
    minimap.offset_right=-16
    minimap.offset_top=42
    minimap.offset_bottom=270
    minimap.configure(city.get("graph",{}),city)
    minimap.open_requested.connect(_show_city_map)
    game_menu=GameMenu.new()
    canvas.add_child(game_menu)
    game_menu.requested.connect(_menu_action)
    game_menu.language_changed.connect(_update_navigation)
    chunk_size=float(city.get("chunk_size",128))
    land_records=city.get("land",{})
    wall_material=_material(Color("#cbb49b"))
    roof_material=_material(Color("#b47a60"))
    flat_roof_material=_material(Color("#96938b"))
    for kind in ["stucco","terracotta","paving","wood","grass","brick"]:
        surface_textures[kind]=Textures.texture(kind)
    for kind in ["stucco","terracotta","paving","wood","brick"]:
        relief_textures[kind]=Textures.relief(surface_textures[kind],0.85 if kind=="stucco" else 1.45)
    Textures.surface(roof_material,surface_textures["terracotta"],0.48,relief_textures["terracotta"],.65)
    Textures.surface(flat_roof_material,surface_textures["stucco"],0.30,relief_textures["stucco"],.28)
    var asphalt:=ShaderMaterial.new()
    asphalt.shader=preload("res://shaders/GeoAsphalt.gdshader")
    road_material=asphalt
    rail_material=_material(Color("#8f8578"))
    var world_environment := WorldEnvironment.new()
    var environment := Environment.new()
    sky_material=ShaderMaterial.new()
    sky_material.shader=preload("res://shaders/GeoSky.gdshader")
    var sky:=Sky.new()
    sky.sky_material=sky_material
    sky.radiance_size=Sky.RADIANCE_SIZE_32
    sky.process_mode=Sky.PROCESS_MODE_REALTIME
    environment.sky=sky
    environment.background_mode=Environment.BG_SKY
    environment.background_color=Color("#a7c7de")
    environment.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
    environment.ambient_light_color=Color("#ffffff")
    environment.ambient_light_energy=0.65
    environment.fog_enabled=true
    environment.fog_density=.0012
    environment.fog_light_color=Color("#d3e3ef")
    environment.fog_sky_affect=.0
    world_environment.environment=environment
    sky_environment=environment
    add_child(world_environment)
    var sun := DirectionalLight3D.new()
    sun.rotation_degrees=Vector3(-55,-35,0)
    sun.light_energy=0.85
    # Optional bounded shadows for the discrete GPU; keep the low-end default light.
    sun.shadow_enabled=OS.get_environment("LIVING_ALIBI_SHADOWS")=="1"
    sun.directional_shadow_max_distance=120.0
    add_child(sun)
    daylight=sun
    precipitation=WeatherVisual.new()
    add_child(precipitation)
    for i in range(ACTIVE_LAMPS):
        var light:=OmniLight3D.new()
        light.light_color=Color("#ffd49b")
        light.light_energy=1.65
        light.omni_range=9.0
        light.shadow_enabled=false
        light.hide()
        add_child(light)
        lamp_pool.append(light)
    var ground := StaticBody3D.new()
    add_child(ground)
    ground_shape=CollisionShape3D.new()
    ground_shape.shape=WorldBoundaryShape3D.new()
    ground.add_child(ground_shape)
    ground_visual=MeshInstance3D.new()
    var floor_mesh := PlaneMesh.new()
    var extent := Vector2(2500,2500)
    for raw in city.get("graph",{}).get("nodes",{}).values():
        var point: Array=raw
        extent=extent.max(Vector2(absf(float(point[0])),absf(float(point[1])))+Vector2(512,512))
    ground_extent=extent
    floor_mesh.size=extent*2.0
    ground_visual.mesh=floor_mesh
    ground_material=_material(Color("#a4a98c"))
    Textures.surface(ground_material,surface_textures["grass"],0.42)
    ground_visual.material_override=ground_material
    add_child(ground_visual)
    _surface(self,terrain.collision_vertices(),ground_material,true)
    mountain_horizon=preload("res://scripts/GeoHorizon.gd").new()
    add_child(mountain_horizon)
    walker=CharacterBody3D.new()
    walker.floor_snap_length=.35
    var capsule := CapsuleShape3D.new()
    capsule.radius=0.32
    capsule.height=1.8
    var collider := CollisionShape3D.new()
    collider.shape=capsule
    walker.add_child(collider)
    head=Node3D.new()
    head.position.y=0.65
    walker.add_child(head)
    var camera := Camera3D.new()
    camera.far=500
    head.add_child(camera)
    home_hands=preload("res://scripts/GeoHomeHands.gd").new()
    camera.add_child(home_hands)
    body_view=preload("res://scripts/GeoBodyView.gd").new()
    camera.add_child(body_view)
    body_view.hide()
    camera.current=true
    add_child(walker)
    var spawn: Array=city.get("spawn",[0,0])
    walker.position=terrain.point_at(Vector2(float(spawn[0]),float(spawn[1])),1.05)
    _stream()
    ready_to_walk=true
    _schedule_street_spawn(Vector2(walker.position.x,walker.position.z))
    Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
    print("VigevanoPreview: loaded ",city.get("counts",{})," active chunks=",chunks.size())

func _material(color: Color) -> StandardMaterial3D:
    var mat := StandardMaterial3D.new()
    mat.albedo_color=color
    mat.cull_mode=BaseMaterial3D.CULL_DISABLED
    mat.roughness=0.9
    return mat

func _input(event: InputEvent) -> void:
    if not ready_to_walk:return
    if event is InputEventKey and event.pressed and not event.echo and event.keycode==KEY_F9 and driving:
        var station: String=background_music.next_station()
        residents.last_message="Radio · "+station
        get_viewport().set_input_as_handled()
        return
    if event is InputEventKey and event.pressed and not event.echo and event.keycode==KEY_F8:
        background_music.toggle()
        residents.last_message=GeoLang.choose("Music toggled","Musica attivata/disattivata")
        get_viewport().set_input_as_handled()
        return
    if event is InputEventKey and event.pressed and not event.echo and event.keycode==KEY_F3:
        hud.visible=not hud.visible
        status_hud.show()
        hud.position=Vector2(320,12)
        return
    if game_menu.visible:
        if event is InputEventKey and event.pressed and not event.echo and event.keycode==KEY_ESCAPE:
            _menu_action("resume")
            get_viewport().set_input_as_handled()
        return
    if phone_panel.visible:
        if event is InputEventKey and event.pressed and event.keycode in [KEY_P,KEY_ESCAPE]:
            _close_phone()
            get_viewport().set_input_as_handled()
        return
    if actions_panel.visible:
        if event is InputEventKey and event.pressed and not event.echo and (event.keycode==KEY_ESCAPE or (event.keycode in [KEY_F,KEY_I,KEY_K] and not get_viewport().gui_get_focus_owner() is TextEdit and not get_viewport().gui_get_focus_owner() is LineEdit)):
            actions_panel.hide()
            var focus:=get_viewport().gui_get_focus_owner()
            if focus!=null:focus.release_focus()
            Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
            get_viewport().set_input_as_handled()
        return
    if chat.visible:
        if event is InputEventKey and event.pressed and event.keycode==KEY_ESCAPE:
            _close_dialogue()
            get_viewport().set_input_as_handled()
        return
    if event is InputEventKey and event.pressed and not event.echo and not city_map.visible:
        var pos:=Vector2(walker.position.x,walker.position.z)
        if seated and event.keycode in [KEY_E,KEY_SPACE,KEY_W,KEY_A,KEY_S,KEY_D,KEY_UP,KEY_DOWN,KEY_LEFT,KEY_RIGHT,KEY_G]:
            _stand_from_seat()
            get_viewport().set_input_as_handled()
            return
        if not driving and residents.connected and not residents.action_pending and (event.keycode in [KEY_W,KEY_A,KEY_S,KEY_D,KEY_UP,KEY_DOWN,KEY_LEFT,KEY_RIGHT,KEY_SPACE] or event.physical_keycode in [KEY_W,KEY_A,KEY_S,KEY_D,KEY_SPACE]):
            for action in residents.world.get("actions",[]):
                if str(action.get("id",""))=="rebirth-wake" and str(residents.world.get("life",{}).get("activity",""))=="SLEEPING":
                    residents.perform("rebirth-wake",pos)
                    get_viewport().set_input_as_handled()
                    return
        if driving:
            if event.keycode==KEY_H:
                driving_effects.honk()
                residents.alert_near(pos,12.0)
            elif event.keycode==KEY_L:
                headlight_mode=(headlight_mode+1)%3
                residents.last_message=GeoLang.choose("Lights: ","Luci: ")+["AUTO","ON","OFF"][headlight_mode]
            elif event.keycode in [KEY_Z,KEY_X,KEY_C]:
                var selected: int=-1 if event.keycode==KEY_Z else (1 if event.keycode==KEY_C else 2)
                drive_indicator=0 if drive_indicator==selected else selected
            elif event.keycode==KEY_G:
                if not drive_exit_pending:
                    drive_exit_pending=true
                    drive_door_wait=0.0 if not driving_light.is_empty() else 0.38
                    residents.last_message=GeoLang.choose("Stopping to exit…","Arresto per scendere…")
            return
        if event.keycode==KEY_H and residents.connected and room.is_empty() and not city_map.home_location.is_empty() and not bool(residents.world.get("confined",false)):
            _select_destination(city_map.home_point())
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_B and residents.connected:
            inspecting_body=not inspecting_body
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_G and residents.connected and room.is_empty():
            if bool(residents.world.get("rebirth",false)) and (int(residents.world.get("life",{}).get("age",0))<18 or str(residents.world.get("life",{}).get("phase",""))!="LINKED_ADULT"):
                residents.last_message="Driving requires adult life / Guida disponibile da adulti."
                _update_navigation()
                get_viewport().set_input_as_handled()
                return
            pending_occupied_car=""
            var command:=_near_vehicle_command(pos)
            if not command.is_empty():
                if command.begins_with("steal-moving:") or command.begins_with("steal-parked:"):
                    pending_occupied_car=command.get_slice(":",1)
                residents.drive_command(command,pos)
            else:
                residents.last_message=GeoLang.choose("Approach a resident car or parked vehicle.","Avvicinati a un’auto o a un veicolo parcheggiato.")
                _update_navigation()
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_P and residents.connected:
            phone_panel.set_viewer(Vector2(walker.position.x,walker.position.z))
            phone_panel.open_phone(residents.world)
            Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_K and residents.connected:
            _open_groceries()
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_I and residents.connected:
            _open_identity()
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_F and residents.connected:
            _open_actions()
            get_viewport().set_input_as_handled()
            return
        if event.keycode==KEY_E:
            if room.is_empty() and not driving and residents.world.get("actions",[]).any(func(a):return str(a.get("id",""))=="local-garage-door"):
                residents.perform("local-garage-door",pos)
                get_viewport().set_input_as_handled()
                return
            var cafe_seat:=_near_terrace_seat(pos)
            if not cafe_seat.is_empty():
                _sit_on_terrace(cafe_seat)
                get_viewport().set_input_as_handled()
                return
            if str(room.get("id",""))=="HOME" and residents.connected and str(residents.world.get("life",{}).get("phase",""))=="CHILDHOOD":
                var local:=pos-room_exit
                if local.distance_to(Vector2(-4.5,0.6))<1.25:
                    if residents.world.get("actions",[]).any(func(a):return str(a.get("id",""))=="rebirth-child-toys"):
                        residents.perform("rebirth-child-toys",pos)
                    get_viewport().set_input_as_handled()
                    return
            if str(room.get("id",""))=="HOME" and residents.connected and str(residents.world.get("life",{}).get("phase",""))!="CHILDHOOD":
                var fixture: String=InteriorScene.home_fixture(pos-room_exit)
                if not fixture.is_empty():
                    _use_home_fixture(fixture,pos)
                    get_viewport().set_input_as_handled()
                    return
            if bool(residents.world.get("confined",false)):
                var id: String="custody-yard-return" if str(room.get("id",""))=="PRISON_YARD" else "custody-yard-enter"
                if residents.world.get("actions",[]).any(func(action):return str(action.get("id",""))==id):
                    residents.perform(id,pos)
                else:residents.last_message=GeoLang.yard_hint(str(residents.world.get("justice",{}).get("status","")),residents.world.get("actions",[]),residents.minute)
                _update_navigation()
                get_viewport().set_input_as_handled()
                return
            if room.is_empty() and residents.connected and bool(residents.world.get("rebirth",false)) and not city_map.home_location.is_empty() and str(residents.world.get("life",{}).get("phase","")) in ["LINKED_ADULT","CHILDHOOD"]:
                var home_at: Vector2=city_map.home_point()
                var nearest_id: String=str(residents.world.get("nearestDistrict",{}).get("id",""))
                var home_id: String=str(city_map.home_location.get("id",""))
                if pos.distance_to(home_at)<=3.5:
                    residents.enter_district(pos,home_id)
                    get_viewport().set_input_as_handled()
                    return
                if nearest_id==home_id and bool(residents.world.get("canEnter",false)):
                    residents.last_message=GeoLang.choose("Approach your marked home entrance.","Avvicinati all'ingresso di casa.")
                    _update_navigation()
                    get_viewport().set_input_as_handled()
                    return
            if room.is_empty() and residents.connected:
                var service:=_near_service(pos)
                if not service.is_empty():
                    if bool(service.get("accessible",false)):
                        residents.enter_district(pos,str(service["location"]["id"]))
                    else:
                        residents.last_message=GeoLang.choose("No staff on duty","Nessun addetto in servizio") if str(service.get("status",""))=="NO_STAFF" else GeoLang.choose("Closed. Opening: %02d:%02d","Chiuso. Apertura: %02d:%02d") % [int(service.get("opens",0))/60,int(service.get("opens",0))%60]
                        _update_navigation()
                    get_viewport().set_input_as_handled()
                    return
            if room.is_empty() and _near_parked_vehicle():
                var nearest: Dictionary=residents.world.get("nearestDistrict",{})
                var door: Dictionary=exterior_doors.get(str(nearest.get("id","")),{})
                if not bool(residents.world.get("canEnter",false)) and (door.is_empty() or pos.distance_to(door["door"])>3.5):
                    residents.last_message="E: building · G: vehicle / E: edificio · G: veicolo"
                    _update_navigation()
                    get_viewport().set_input_as_handled()
                    return
            if _near_workshop_computer():
                _open_workshop_computer()
                get_viewport().set_input_as_handled()
                return
            if _near_office_computer() and _has_office_workspace():
                _open_actions(true)
                get_viewport().set_input_as_handled()
                return
            if not room.is_empty() and pos.distance_to(room_exit+Vector2(0,5.6))>3.0:
                residents.last_message=GeoLang.choose("Walk to the exit door first.","Avvicinati alla porta di uscita.")
                _update_navigation()
                get_viewport().set_input_as_handled()
                return
            residents.enter_district(pos)
            get_viewport().set_input_as_handled()
            return
        elif event.keycode==KEY_T or event.physical_keycode==KEY_T:
            var facing:=Vector2(-walker.basis.z.x,-walker.basis.z.z).normalized()
            chat_target=residents.nearby_talker(pos,false,facing)
            if not residents.connected:
                residents.last_message="Reconnecting / Riconnessione..."
            elif residents.action_pending:
                residents.last_message="Wait for the current reply / Attendi la risposta."
            elif not chat_target.is_empty() and bool(residents.people[chat_target].get("talkable",false)):
                residents.begin_conversation(chat_target)
                chat.open_for(chat_target)
                Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
                residents.last_message="Speak now / Parla ora · Enter to send · Esc to leave"
            elif not chat_target.is_empty():
                residents.last_message=GeoLang.choose("This person cannot talk right now.","Questa persona non può parlare ora.")
            else:
                residents.last_message=GeoLang.choose("Approach a person within 6 m.","Avvicinati a una persona entro 6 m.")
                print("Talk target unavailable: visible_people=",residents.people.size()," pos=",pos)
            _update_navigation()
            get_viewport().set_input_as_handled()
            return
    if bool(residents.world.get("confined",false)) and event is InputEventKey and event.keycode==KEY_M:return
    if event is InputEventKey and event.pressed and not event.echo and (event.keycode==KEY_M or (event.keycode==KEY_ESCAPE and city_map.visible)):
        city_map.visible=not city_map.visible
        if city_map.visible:city_map.focus_player()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE if city_map.visible else Input.MOUSE_MODE_CAPTURED
        _update_minimap()
        city_map.queue_redraw()
        get_viewport().set_input_as_handled()
        return
    if city_map.visible:
        if event is InputEventKey and event.pressed and not event.echo:
            if event.keycode==KEY_H:city_map.focus_home()
            elif event.keycode==KEY_C:city_map.focus_player()
            elif event.keycode==KEY_O:city_map.fit_city()
        return
    if event is InputEventKey and event.pressed and not event.echo and event.keycode==KEY_N:
        minimap_enabled=not minimap_enabled
        _update_minimap()
        get_viewport().set_input_as_handled()
        return
    if event is InputEventMouseButton and event.pressed and event.button_index==MOUSE_BUTTON_LEFT:
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
    if event is InputEventKey and event.pressed and not event.echo and event.keycode==KEY_ESCAPE:
        if driving:return
        game_menu.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        get_viewport().set_input_as_handled()
        return
    if event is InputEventMouseMotion and Input.mouse_mode==Input.MOUSE_MODE_CAPTURED:
        if driving:
            head.rotation.y=clampf(head.rotation.y-event.relative.x*0.0025,-1.0,1.0)
            head.rotation.x=clampf(head.rotation.x-event.relative.y*0.0025,-0.5,0.45)
        else:
            walker.rotate_y(-event.relative.x*0.0025)
            head.rotation.x=clampf(head.rotation.x-event.relative.y*0.0025,-1.45,1.45)

func _menu_action(action: String) -> void:
    game_menu.hide()
    Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
    match action:
        "map":
            if room.is_empty():
                _show_city_map()
        "identity":
            if residents.connected:_open_identity()
        "actions":
            if residents.connected:_open_actions()
        "phone":
            if residents.connected:
                phone_panel.set_viewer(Vector2(walker.position.x,walker.position.z))
                phone_panel.open_phone(residents.world)
                Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        "quit":get_tree().quit()

func _update_ambience(delta: float) -> void:
    audio_timer-=delta
    if audio_timer<=0.0:
        audio_timer=0.5
        audio_car=null
        audio_crowd=null
        var car_distance:=28.0
        var crowd_distance:=10.0
        for node in commute_models.values():
            var distance: float=walker.position.distance_to(node.position)
            if distance<car_distance:
                car_distance=distance
                audio_car=node.position
        for actor in traffic.actors:
            var node: Node3D=actor["node"]
            if not is_instance_valid(node):continue
            var distance:=walker.position.distance_to(node.position)
            if actor["mode"]=="drive" and distance<car_distance:
                car_distance=distance
                audio_car=node.position
            elif actor["mode"]=="walk" and distance<crowd_distance:
                crowd_distance=distance
                audio_crowd=node.position
        for record in residents.people.values():
            var node: Node3D=record["node"]
            var distance:=walker.position.distance_to(node.position)
            if distance<crowd_distance:
                crowd_distance=distance
                audio_crowd=node.position
    var outside:=room.is_empty()
    var at:=walker.position
    var nature: Variant=at+Vector3(5,0,5) if outside else null
    town_audio.update_scene(delta,at,not outside,residents.world,null,audio_car,audio_crowd,nature,Vector3.ZERO)
    town_audio.update_local(0.0,false,not outside,at,residents.world,null,nature)

func _pedestrian_hit() -> void:
    if driving:return
    pedestrian_fall=3.0
    impact_flash=1.0
    residents.last_message=GeoLang.choose("Traffic accident · recovering","Incidente stradale · ripresa")

func _physics_process(delta: float) -> void:
    if not ready_to_walk:return
    if rest_visual_timer>0.0:
        rest_visual_timer=maxf(0.0,rest_visual_timer-delta)
        rest_overlay.color=Color(0,0,0,smoothstep(0.0,.45,rest_visual_timer)*(1.0-smoothstep(2.0,2.5,rest_visual_timer)))
    if seated and terrace_seat.is_empty() and str(room.get("id",""))!="HOME":_stand_from_seat()
    if seated and not terrace_seat.is_empty():
        var chair: Vector2=terrace_seat["chair"]
        if not room.is_empty() or driving or pedestrian_fall>0.0 or not residents.connected or not CafeSeats.allowed(residents.world,residents.minute) or CafeSeats.occupied(chair,residents.world.get("residents",[])) or Vector2(walker.position.x,walker.position.z).distance_to(terrace_seat["approach"])>1.3:
            _stand_from_seat()
    if fridge_panel_open and (not actions_panel.visible or str(room.get("id",""))!="HOME"):
        fridge_panel_open=false
        if is_instance_valid(interior_node):interior_node.set_fridge_open(false)
    if is_instance_valid(home_hands) and (str(room.get("id",""))!="HOME" or driving or game_menu.visible or chat.visible or phone_panel.visible or city_map.visible):
        home_hands.cancel()
    if safe_spawn_pending:
        safe_spawn_pending=false
        _resolve_street_spawn()
    mountain_horizon.position=Vector3(walker.position.x,0,walker.position.z)
    mountain_horizon.visible=room.is_empty() and daylight.light_energy>0.13
    map_timer+=delta
    if map_timer>=0.16:
        map_timer=0.0
        _update_minimap()
    var direction := Vector3.ZERO
    traffic.update_traffic(Vector2(walker.position.x,walker.position.z),delta)
    var second:=Signals.seconds()
    if second!=last_signal_second:
        last_signal_second=second
        for chunk in chunks.values():
            for control in chunk.get_node("RoadControls").get_children():
                Signals.update(control,second)
    property_scenery.animate(delta,walker.position,driving)
    if not is_instance_valid(fire_visual):
        fire_visual=FireVisual.new()
        add_child(fire_visual)
    var incident=residents.world.get("fireVisual")
    fire_visual.sync(incident if incident is Dictionary else {},walker.position,room.is_empty() and residents.connected)
    fire_visual.animate(delta)
    _animate_patrols(delta)
    _animate_commutes(delta)
    impact_flash=maxf(0.0,impact_flash-delta*2.0)
    impact_overlay.color=Color(0.8,0.15,0.05,impact_flash*0.32)
    residents.update_residents(Vector2(walker.position.x,walker.position.z),delta)
    if is_instance_valid(body_view):
        body_view.visible=inspecting_body and not driving and not chat.visible and not actions_panel.visible and not game_menu.visible and not phone_panel.visible and not city_map.visible
        if body_view.visible:body_view.sync(residents.world.get("tattoos",[]))
    if chat.visible and chat.input.editable and not residents.action_pending and (residents.conversation_id.is_empty() or not residents.people.has(chat_target) or not bool(residents.people[chat_target].get("talkable",false))):
        residents.end_conversation()
        chat.finish("They had to leave / Dovevano andare · Esc")
    _update_ambience(delta)
    precipitation.update_weather(residents.world.get("weather",{}),walker.position,_weather_sheltered(),delta)
    if phone_panel.visible:phone_panel.refresh(residents.world,residents.last_message,residents.action_pending)
    var life: Dictionary=residents.world.get("life",{})
    var linked:=bool(residents.world.get("rebirth",false))
    if linked and str(life.get("phase",""))=="CHOICE":
        prologue_timer=0.0
        if not auto_birth_attempted and residents.connected and not residents.action_pending and not residents.awaiting_home_snapshot and not game_menu.visible:
            if residents.world.get("actions",[]).any(func(a):return str(a.get("id",""))=="rebirth-birth-now"):
                residents.perform("rebirth-birth-now",Vector2(walker.position.x,walker.position.z))
                if residents.action_pending:
                    auto_birth_attempted=true
                    actions_panel.hide()
                    Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
        if residents.action_pending and residents.pending_action_label.begins_with("action:rebirth-wait"):
            var seconds:=int((Time.get_ticks_msec()-residents.action_started_msec)/1000)
            residents.last_message=GeoLang.choose("Simulating the city · %d s elapsed","Simulazione della città · %d s trascorsi") % seconds
        elif residents.connected and not residents.action_pending and not residents.awaiting_home_snapshot:
            if not actions_panel.visible and not game_menu.visible:
                _open_actions()
    else:
        auto_birth_attempted=false
    if linked and str(life.get("phase",""))=="CHILDHOOD" and residents.connected:
        if residents.world.get("actions",[]).any(func(a):return str(a.get("id",""))=="rebirth-prologue-step"):
            prologue_timer+=delta
            if prologue_timer>=10.0 and not residents.action_pending and not residents.awaiting_home_snapshot and not actions_panel.visible and not game_menu.visible and not chat.visible and not phone_panel.visible and not city_map.visible:
                prologue_timer=0.0
                residents.perform("rebirth-prologue-step",Vector2(walker.position.x,walker.position.z))
    else:prologue_timer=0.0
    var age:=int(life.get("age",0)) if linked else -1
    if age!=linked_age:
        linked_age=age
        head.position.y=0.18 if age>=0 and age<6 else (0.35 if age>=6 and age<13 else (0.52 if age>=13 and age<18 else 0.65))
    if driving:
        head.position=Vector3(0,0.55,0.32) if not driving_light.is_empty() else (Vector3(-0.48,1.05,0.28) if driving_bus or driving_truck else Vector3(-0.33,0.30,0.20))
        _drive_frame(delta)
        return
    if pedestrian_fall>0.0:
        pedestrian_fall=maxf(0.0,pedestrian_fall-delta)
        var fall: float=minf(1.0,pedestrian_fall*1.7)
        head.position.y=lerpf(0.65,-0.7,fall)
        head.rotation.z=lerpf(0.0,0.75,fall)
        walker.velocity=Vector3.ZERO
        if pedestrian_fall<=0.0:
            head.position.y=0.65
            head.rotation.z=0.0
        return
    movement_notice="Menu open / Menu aperto · Esc" if game_menu.visible else Movement.block_reason(city_map.visible,chat.visible,actions_panel.visible,phone_panel.visible,shared_mode,residents.has_snapshot,residents.world,str(room.get("id","")))
    if movement_notice!=movement_block_logged:
        if not movement_notice.is_empty():
            print("Walk blocked: ",movement_notice," phase=",life.get("phase","")," activity=",life.get("activity","")," canWalk=",life.get("canWalk",false)," health=",residents.world.get("health","?")," emergency=",residents.world.get("pedestrianEmergencyStatus","NONE"))
        elif not movement_block_logged.is_empty():print("Walk unblocked")
        movement_block_logged=movement_notice
    if not movement_notice.is_empty():
        walker.velocity.x=0
        walker.velocity.z=0
        blocked_seconds=0.0
        street_timer+=delta
        if street_timer>=0.5:
            street_timer=0
            _update_navigation()
        return
    if seated:
        if Input.is_physical_key_pressed(KEY_W) or Input.is_physical_key_pressed(KEY_A) or Input.is_physical_key_pressed(KEY_S) or Input.is_physical_key_pressed(KEY_D) or Input.is_physical_key_pressed(KEY_SPACE):
            _stand_from_seat()
        else:
            walker.velocity=Vector3.ZERO
            head.position=walker.basis.inverse()*seat_camera_offset
            return
    if Input.is_physical_key_pressed(KEY_W) or Input.is_key_pressed(KEY_W) or Input.is_physical_key_pressed(KEY_UP):direction.z-=1
    if Input.is_physical_key_pressed(KEY_S) or Input.is_key_pressed(KEY_S) or Input.is_physical_key_pressed(KEY_DOWN):direction.z+=1
    if Input.is_physical_key_pressed(KEY_A) or Input.is_key_pressed(KEY_A) or Input.is_physical_key_pressed(KEY_LEFT):direction.x-=1
    if Input.is_physical_key_pressed(KEY_D) or Input.is_key_pressed(KEY_D) or Input.is_physical_key_pressed(KEY_RIGHT):direction.x+=1
    direction=walker.basis*direction.normalized()
    var cycling:=room.is_empty() and bool(residents.world.get("cycling",false))
    var in_cell:=str(room.get("id","")) in ["CUSTODY","PRISON_CELL"]
    var speed := 2.0 if in_cell else (7.0 if cycling else (5.8 if Input.is_physical_key_pressed(KEY_SHIFT) else 3.0))
    if linked:
        speed*=0.72 if age<13 else (0.88 if age<18 else 1.0)
        # Injured but conscious players retain control; health reduces speed.
        var health:=float(residents.world.get("health",100.0))
        speed*=lerpf(0.5,1.0,clampf(health/60.0,0.0,1.0))
        if room.is_empty():
            var district: Dictionary=residents.world.get("playerDistrict",{})
            if not district.is_empty():
                var center:=Vector2(float(district["x"]),float(district["z"]))
                var current:=Vector2(walker.position.x,walker.position.z)
                var predicted:=current+Vector2(direction.x,direction.z)*speed*delta
                if Movement.outside_limit(life,center,current,predicted):
                    direction=Vector3.ZERO
                    movement_notice=GeoLang.choose("District boundary · F: travel","Limite del quartiere · F: spostamenti")
    var target_velocity:=Vector2(direction.x,direction.z)*speed
    var horizontal:=Vector2(walker.velocity.x,walker.velocity.z)
    horizontal=horizontal.move_toward(target_velocity,delta*(20.0 if direction.is_zero_approx() else 16.0))
    walker.velocity.x=horizontal.x
    walker.velocity.z=horizontal.y
    if not walker.is_on_floor():walker.velocity.y-=9.8*delta
    elif not cycling and not bool(residents.world.get("confined",false)) and Input.is_action_just_pressed("ui_accept") and Input.is_physical_key_pressed(KEY_SPACE):walker.velocity.y=4.3
    else:walker.velocity.y=0
    var before:=walker.position
    var was_grounded:=walker.is_on_floor()
    walker.move_and_slide()
    var moved:=Vector2(before.x,before.z).distance_to(Vector2(walker.position.x,walker.position.z))
    var surface: String="wood" if not room.is_empty() else ("asphalt" if not street_name.is_empty() else "grass")
    town_audio.footstep(moved,surface,Input.is_physical_key_pressed(KEY_SHIFT),walker.is_on_floor(),not cycling)
    if not was_grounded and walker.is_on_floor():town_audio.play_effect("landing")
    if direction.length_squared()>0.01 and Vector2(before.x,before.z).distance_to(Vector2(walker.position.x,walker.position.z))<0.005:
        blocked_seconds+=delta
        if blocked_seconds>0.7:movement_notice="Obstacle / Ostacolo · try another direction / cambia direzione"
    else:
        blocked_seconds=0.0
    _stream()
    street_timer+=delta
    if street_timer>=0.5:
        street_timer=0
        _update_navigation()

# The previous infinite WorldBoundaryShape prevented any descent below y=0.
# Split the flat ground into collision-complete tiles around the real ramp holes.
func _sync_parking_ground() -> void:
    if not is_instance_valid(ground_shape):return
    var holes: Array[Rect2]=property_scenery.parking_holes()
    var signature:=hash(holes)
    if signature==parking_ground_key:return
    parking_ground_key=signature
    parking_holes_cache=holes
    # Land polygons are separate meshes above the ground. Clip them too,
    # otherwise grass/parking asphalt can visually seal an open ramp.
    for chunk in chunks.values()+pending_chunks.values():
        for child in chunk.get_children():
            if child is MeshInstance3D and child.has_meta("parking_land_source"):
                child.mesh=_parking_land_mesh(child.get_meta("parking_land_source"))
    if is_instance_valid(parking_ground):
        remove_child(parking_ground)
        parking_ground.queue_free()
        parking_ground=null
    ground_shape.set_deferred("disabled",not holes.is_empty())
    ground_visual.visible=holes.is_empty()
    if holes.is_empty():return
    parking_ground=Node3D.new()
    parking_ground.name="ParkingGroundCutouts"
    add_child(parking_ground)
    var xs: Array[float]=[-ground_extent.x,ground_extent.x]
    var zs: Array[float]=[-ground_extent.y,ground_extent.y]
    for hole in holes:
        xs.append(hole.position.x)
        xs.append(hole.end.x)
        zs.append(hole.position.y)
        zs.append(hole.end.y)
    xs.sort()
    zs.sort()
    for i in range(xs.size()-1):
        for j in range(zs.size()-1):
            var size:=Vector2(xs[i+1]-xs[i],zs[j+1]-zs[j])
            if size.x<.001 or size.y<.001:continue
            var middle:=Vector2((xs[i]+xs[i+1])*.5,(zs[j]+zs[j+1])*.5)
            if holes.any(func(h: Rect2):return h.has_point(middle)):continue
            var surface:=MeshInstance3D.new()
            var mesh:=PlaneMesh.new()
            mesh.size=size
            surface.mesh=mesh
            surface.material_override=ground_material
            surface.position=Vector3(middle.x,0,middle.y)
            parking_ground.add_child(surface)
            var body:=StaticBody3D.new()
            body.position=Vector3(middle.x,-.20,middle.y)
            var collider:=CollisionShape3D.new()
            var shape:=BoxShape3D.new()
            shape.size=Vector3(size.x,.40,size.y)
            collider.shape=shape
            body.add_child(collider)
            parking_ground.add_child(body)

func _parking_pose(x: float,z: float) -> Vector3:
    return Vector3(x,1.05+property_scenery.parking_height(Vector2(x,z)),z)

static func stream_prefetch_margin(size: float,speed_kmh: float) -> float:
    return minf(size*.75,40.0+absf(speed_kmh)/3.6*1.5)

static func stream_essential(at: Vector2i,center: Vector2i) -> bool:
    return absi(at.x-center.x)<=1 and absi(at.y-center.y)<=1

func _cancel_pending_chunk(key: String) -> void:
    var node: Node3D=pending_chunks.get(key)
    pending_chunks.erase(key)
    if is_instance_valid(node):
        remove_child(node)
        node.queue_free()

func _stream() -> void:
    if not room.is_empty():return
    var pos:=Vector2(walker.position.x,walker.position.z)
    var cell:=Vector2i(floori(pos.x/chunk_size),floori(pos.y/chunk_size))
    var jump: bool=chunks.is_empty() or absi(cell.x-loaded_cell.x)>1 or absi(cell.y-loaded_cell.y)>1
    var changed_cell: bool=cell!=loaded_cell
    loaded_cell=cell
    var stream_started:=Time.get_ticks_msec()
    var wanted: Dictionary={}
    var local:=pos-Vector2(cell)*chunk_size
    # Prefetch the next row/column while the player is still well inside
    # the existing collision-complete neighborhood.
    var margin:=stream_prefetch_margin(chunk_size,server_drive_speed if driving else 0.0)
    var min_x: int=-2 if local.x<margin else -1
    var max_x: int=2 if local.x>chunk_size-margin else 1
    var min_y: int=-2 if local.y<margin else -1
    var max_y: int=2 if local.y>chunk_size-margin else 1
    var missing: Array[Vector2i]=[]
    for y in range(min_y,max_y+1):
        for x in range(min_x,max_x+1):
            var at:=cell+Vector2i(x,y)
            var key: String="%s,%s" % [at.x,at.y]
            if not city["chunks"].has(key):continue
            wanted[key]=true
            if not chunks.has(key):missing.append(at)
    missing.sort_custom(func(a: Vector2i,b: Vector2i):
        var da:=Vector2(a-cell).length_squared()
        var db:=Vector2(b-cell).length_squared()
        if da!=db:return da<db
        return pos.distance_squared_to((Vector2(a)+Vector2(0.5,0.5))*chunk_size)<pos.distance_squared_to((Vector2(b)+Vector2(0.5,0.5))*chunk_size))
    for key in pending_chunks.keys():
        if jump or not wanted.has(key):_cancel_pending_chunk(key)
    var built_count:=0
    for at in missing:
        var essential:=stream_essential(at,cell)
        if jump and not essential:continue
        if not jump and built_count>=1:break
        var key: String="%s,%s" % [at.x,at.y]
        if essential:
            # Collision safety first: if the player reaches a still-building
            # tile, discard the unfinished prefetch and build it immediately.
            if pending_chunks.has(key):_cancel_pending_chunk(key)
            _build_chunk(key,city["chunks"][key])
            built_count+=1
        elif pending_chunks.is_empty():
            # At most one background prefetch; all scene work stays on main thread.
            _build_chunk(key,city["chunks"][key],true)
            break
    var removed:=0
    for key in chunks.keys():
        if wanted.has(key):continue
        var old: Node3D=chunks[key]
        remove_child(old)
        old.queue_free()
        chunks.erase(key)
        removed+=1
        if not jump and removed>=1:break
    var stream_ms:=Time.get_ticks_msec()-stream_started
    if built_count>0 and (stream_ms>20 or jump):print("City streaming: ",stream_ms," ms, built=",built_count,", cell=",cell,", spawn=",jump)
    if changed_cell:_update_navigation()

func _show_city_map() -> void:
    if bool(residents.world.get("confined",false)):return
    city_map.show()
    city_map.focus_player()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
    _update_minimap()

func _update_minimap() -> void:
    if not is_instance_valid(minimap):return
    minimap.visible=minimap_enabled and room.is_empty() and not city_map.visible and not game_menu.visible and not actions_panel.visible and not phone_panel.visible and not chat.visible
    if not minimap.visible:return
    minimap.player=Vector2(walker.position.x,walker.position.z)
    minimap.heading=walker.rotation.y
    minimap.route=city_map.route
    minimap.street_name=street_name
    minimap.queue_redraw()

func _select_destination(point: Vector2) -> void:
    map_route_origin=Vector2(INF,INF)
    route_destination=point
    has_destination=true
    _update_navigation()

# Exterior interaction names belong in the HUD, not floating world labels.
func _sync_city_services(pos: Vector2) -> void:
    var services: Array=residents.world.get("phone",{}).get("services",[])
    var marks: Array=[]
    var active: Dictionary={}
    for service in services:
        var loc: Dictionary=service.get("location",{})
        if loc.is_empty():continue
        var id:=str(loc.get("id",""))
        var name:=GeoLang.choose(str(loc.get("label","")),str(service.get("italian","")))
        var at:=Vector2(float(loc["x"]),float(loc["z"]))
        if str(service.get("status",""))=="NO_BUILDING":continue
        marks.append({"name":name,"point":[at.x,at.y]})
        if id=="FUEL_STATION":
            # The logical fuel location is an open service, not a building facade.
            # A non-solid overhead marker avoids placing a pump in an unverified road lane.
            if room.is_empty() and at.distance_to(pos)<=160:
                active[id]=true
                if not service_boards.has(id):
                    var marker:=Node3D.new()
                    add_child(marker)
                    marker.position=Vector3(at.x,4.0,at.y)
                    var sign_label:=Label3D.new()
                    sign_label.name="ServiceName"
                    sign_label.font_size=64
                    sign_label.pixel_size=0.012
                    sign_label.billboard=BaseMaterial3D.BILLBOARD_ENABLED
                    sign_label.modulate=Color("#ffebba")
                    sign_label.outline_size=12
                    marker.add_child(sign_label)
                    service_boards[id]=marker
                service_boards[id].get_node("ServiceName").text=name
            continue
        if not bool(service.get("enterable",false)):continue
        var facade=loc.get("facade")
        if not facade is Dictionary:continue
        var normal:=Vector2(float(facade["normalX"]),float(facade["normalZ"]))
        var wall:=Vector2(float(facade["wallX"]),float(facade["wallZ"]))
        exterior_doors[id]={"door":wall,"normal":normal,"spawn":at,"synthetic":true}
        if not room.is_empty() or at.distance_to(pos)>110:continue
        active[id]=true
        if not service_boards.has(id):
            var new_board:=Node3D.new()
            add_child(new_board)
            var front:=wall+normal*.14
            new_board.position=Vector3(front.x,0,front.y)
            new_board.rotation.y=atan2(normal.x,normal.y)
            var door_mesh:=BoxMesh.new()
            door_mesh.size=Vector3(1.3,2.16,.08)
            var panel:=MeshInstance3D.new()
            panel.mesh=door_mesh
            panel.position=Vector3(0,1.08,0)
            panel.material_override=_material(Color("#59493d"))
            new_board.add_child(panel)
            var mesh:=BoxMesh.new()
            mesh.size=Vector3(clampf(name.length()*.13,1.65,3.3),.46,.09)
            var plate:=MeshInstance3D.new()
            plate.mesh=mesh
            plate.position.y=2.43
            var mat:=StandardMaterial3D.new()
            mat.albedo_color=Color("#264e43")
            mat.emission_enabled=true
            mat.emission=Color("#315d50")
            mat.emission_energy_multiplier=.5
            plate.material_override=mat
            new_board.add_child(plate)
            var label:=Label3D.new()
            label.name="ServiceName"
            label.font_size=52
            label.pixel_size=.004
            label.modulate=Color("#fff0cc")
            label.position=Vector3(0,2.43,.052)
            new_board.add_child(label)
            var status:=Label3D.new()
            status.name="ServiceStatus"
            status.font_size=34
            status.pixel_size=.004
            status.position=Vector3(0,1.6,.052)
            new_board.add_child(status)
            service_boards[id]=new_board
        var board: Node3D=service_boards[id]
        board.get_node("ServiceName").text=name
        var available: bool=bool(service.get("accessible",false))
        var status_text: String=GeoLang.choose("OPEN","APERTO") if available else (GeoLang.choose("NO STAFF","SENZA PERSONALE") if str(service.get("status",""))=="NO_STAFF" else GeoLang.choose("CLOSED","CHIUSO"))
        board.get_node("ServiceStatus").text=status_text
        board.get_node("ServiceStatus").modulate=Color("#a9ffc7") if available else Color("#ffb69a")
    for id in service_boards.keys():
        if not active.has(id):
            service_boards[id].queue_free()
            service_boards.erase(id)
    var digest:=hash(marks)
    if digest!=service_landmarks_key:
        service_landmarks_key=digest
        city_map.service_landmarks=marks
        minimap.service_landmarks=marks
        city_map.queue_redraw()
        minimap.queue_redraw()

func _near_service(pos: Vector2) -> Dictionary:
    var best: float=4.0
    var result: Dictionary={}
    for service in residents.world.get("phone",{}).get("services",[]):
        if not bool(service.get("enterable",false)):continue
        var loc: Dictionary=service.get("location",{})
        if loc.is_empty():continue
        var at:=Vector2(float(loc["x"]),float(loc["z"]))
        var distance:=pos.distance_to(at)
        if distance<best:
            best=distance
            result=service
    return result

func _near_intercom(entrances: Array,pos: Vector2) -> String:
    var best:=4.0
    var result:=""
    for door in entrances:
        var at:=Vector2(float(door["x"]),float(door["z"]))
        var distance:=at.distance_to(pos)
        if distance<best:
            best=distance
            result=str(door.get("label",""))
    return result

func _near_parked_vehicle() -> bool:
    return not _near_vehicle_command(Vector2(walker.position.x,walker.position.z)).is_empty()

# Use the same target for the HUD and the actual entry command.
func _near_vehicle_command(pos: Vector2) -> String:
    var facing:=Vector2(-walker.basis.z.x,-walker.basis.z.z).normalized()
    var candidates: Array=[
        [owned_car,"start"],[own_scooter,"start-scooter"],[own_motorcycle,"start-motorcycle"],
        [reserve_scooter,"steal-scooter"],[reserve_motorcycle,"steal-motorcycle"],
        [reserve_truck,"steal-truck"],[reserve_bus,"steal-bus"]]
    if not civilian_id.is_empty():candidates.append([civilian_car,"steal-parked:"+civilian_id])
    for id in commute_models:
        if not str(id).begins_with("npc-car-"):continue
        var prefix: String="steal-moving:" if commute_motion.has(id) else "steal-parked:"
        if not commute_motion.has(id) and str(commute_goals.get(id,{}).get("trip",""))!="parked":continue
        candidates.append([commute_models[id],prefix+str(id)])
    var best: String=""
    var best_score: float=INF
    for candidate in candidates:
        var vehicle: Node3D=candidate[0]
        if not is_instance_valid(vehicle) or not vehicle.visible:continue
        var offset:=Vector2(vehicle.position.x,vehicle.position.z)-pos
        var distance:=offset.length()
        if distance>4.5:continue
        var alignment:=facing.dot(offset.normalized()) if distance>0.1 else 1.0
        var score:=distance+(1.0-alignment)*2.0
        if score<best_score:
            best_score=score
            best=str(candidate[1])
    return best

func _resolve_home_location(home: Dictionary) -> Dictionary:
    if home.is_empty():
        home_door_key=""
        home_door.clear()
        if is_instance_valid(home_sign):home_sign.queue_free()
        home_sign=null
        return {}
    var anchor:=Vector2(float(home["x"]),float(home["z"]))
    var key: String="%s:%s:%s" % [home.get("id",""),anchor.x,anchor.y]
    if home_door_key!=key:
        home_door_key=key
        var cell:=Vector2i(floori(anchor.x/chunk_size),floori(anchor.y/chunk_size))
        var buildings: Array=[]
        for y in range(cell.y-1,cell.y+2):
            for x in range(cell.x-1,cell.x+2):
                buildings.append_array(city["chunks"].get("%s,%s" % [x,y],{}).get("buildings",[]))
        var facade=home.get("facade")
        if facade is Dictionary:
            home_door={"door":Vector2(float(facade["wallX"]),float(facade["wallZ"])),"normal":Vector2(float(facade["normalX"]),float(facade["normalZ"])),"spawn":anchor,"synthetic":true}
        else:home_door=DoorPlacement.home_door(buildings,anchor)
        if is_instance_valid(home_sign):home_sign.queue_free()
        home_sign=null
    var resolved:=home.duplicate()
    if not home_door.is_empty():
        var at: Vector2=home_door["spawn"]
        resolved["x"]=at.x
        resolved["z"]=at.y
    return resolved

func _sync_home_sign(pos: Vector2,home: Dictionary) -> void:
    if home.is_empty():
        if is_instance_valid(home_sign):home_sign.hide()
        return
    var at:=Vector2(float(home["x"]),float(home["z"]))
    var show_sign: bool=room.is_empty() and at.distance_to(pos)<110.0
    if not show_sign:
        if is_instance_valid(home_sign):home_sign.hide()
        return
    if not is_instance_valid(home_sign):
        home_sign=Node3D.new()
        add_child(home_sign)
        var normal: Vector2=home_door.get("normal",Vector2(0,1))
        var wall: Vector2=home_door.get("door",at)
        home_sign.position=Vector3(wall.x+normal.x*.15,0,wall.y+normal.y*.15)
        home_sign.rotation.y=atan2(normal.x,normal.y)
        if bool(home_door.get("synthetic",false)):
            var door_mesh:=BoxMesh.new()
            door_mesh.size=Vector3(1.15,2.1,.08)
            var panel:=MeshInstance3D.new()
            panel.mesh=door_mesh
            panel.position=Vector3(0,1.05,0)
            panel.material_override=_material(Color("#634b39"))
            home_sign.add_child(panel)
        var plate:=MeshInstance3D.new()
        var board:=BoxMesh.new()
        board.size=Vector3(1.75,.40,.08)
        plate.mesh=board
        plate.position=Vector3(0,2.5,.04)
        var material:=StandardMaterial3D.new()
        material.albedo_color=Color("#183d30")
        material.emission_enabled=true
        material.emission=Color("#2d6e4a")
        material.emission_energy_multiplier=.65
        plate.material_override=material
        home_sign.add_child(plate)
        home_sign_label=Label3D.new()
        home_sign_label.position=Vector3(0,2.5,.10)
        home_sign_label.font_size=48
        home_sign_label.pixel_size=.005
        home_sign_label.modulate=Color("#b7ffd1")
        home_sign_label.outline_size=4
        home_sign.add_child(home_sign_label)
        if home_door.is_empty():home_sign_label.billboard=BaseMaterial3D.BILLBOARD_ENABLED
        var lamp:=OmniLight3D.new()
        lamp.position=Vector3(0,2.3,.60)
        lamp.light_color=Color("#a3ffc4")
        lamp.light_energy=1.2
        lamp.omni_range=5.0
        lamp.shadow_enabled=false
        home_sign.add_child(lamp)
    var family: Dictionary=residents.world.get("life",{}).get("familyScene",{})
    home_sign_label.text=GeoLang.choose("CARE HOME","CASA FAMIGLIA") if bool(family.get("careHome",false)) else GeoLang.choose("MY HOME","CASA MIA")
    home_sign.show()

func _home_direction(pos: Vector2,target: Vector2) -> String:
    var offset:=target-pos
    if offset.length()<3.0:return GeoLang.choose("at the entrance","all'ingresso")
    var forward:=Vector2(-walker.basis.z.x,-walker.basis.z.z).normalized()
    var side:=Vector2(-forward.y,forward.x)
    var dir:=offset.normalized()
    if dir.dot(forward)>.70:return GeoLang.choose("ahead","davanti")
    if dir.dot(forward)<-.70:return GeoLang.choose("behind","dietro")
    return GeoLang.choose("right","destra") if dir.dot(side)>0 else GeoLang.choose("left","sinistra")

func _update_navigation() -> void:
    if not is_instance_valid(walker) or not is_instance_valid(city_map):return
    _update_daylight()
    if residents.connected or not room.is_empty():
        property_scenery.sync(residents.world.get("propertyScenery",{}) if room.is_empty() else {})
        _sync_parking_ground()
    var pos:=Vector2(walker.position.x,walker.position.z)
    var raw_home: Dictionary=residents.world.get("homeLocation") if residents.world.get("homeLocation") is Dictionary else {}
    var home:=_resolve_home_location(raw_home)
    _sync_home_sign(pos,home)
    var family: Dictionary=residents.world.get("life",{}).get("familyScene",{})
    if str(room.get("id",""))=="HOME" and is_instance_valid(interior_node):
        interior_node.sync_family_decor(family)
    _sync_square_festival(pos,str(family.get("holiday","")))
    if city_map.home_location!=home:
        city_map.home_location=home
        minimap.home_location=home
        city_map.queue_redraw()
        minimap.queue_redraw()
    city_map.player=room_exit if not room.is_empty() else pos
    var intercom:=_near_intercom(residents.world.get("entrances",[]),pos) if room.is_empty() and residents.connected else ""
    district_sign.hide()
    _sync_city_services(pos)
    var talk_hint: String=""
    var facing:=Vector2(-walker.basis.z.x,-walker.basis.z.z).normalized()
    var focused: String=residents.nearby_talker(pos,false,facing) if residents.connected else ""
    if not focused.is_empty():
        talk_hint=GeoLang.choose("T: speak","T: parla") if bool(residents.people[focused].get("talkable",false)) else GeoLang.choose("Person unavailable","Persona non disponibile")
    var hint: String=talk_hint if not talk_hint.is_empty() else (GeoLang.choose("F: activities","F: attività") if not room.is_empty() else GeoLang.choose("Explore","Esplora"))
    if not room.is_empty() and not bool(residents.world.get("confined",false)):
        hint+=" · "+(GeoLang.choose("E: exit","E: esci") if pos.distance_to(room_exit+Vector2(0,5.6))<=3.0 else GeoLang.choose("Exit at the door","Uscita vicino alla porta"))
    if room.is_empty() and residents.connected and not driving and not _near_occupied_car(pos).is_empty():
        hint+=" · "+GeoLang.choose("G: take resident car","G: prendi auto del conducente")
    if str(room.get("id",""))=="HOME":
        var local:=pos-room_exit
        if str(residents.world.get("life",{}).get("activity",""))=="SLEEPING":
            hint=GeoLang.choose("F: wake up","F: svegliati")
        elif seated:
            hint=GeoLang.choose("E or Space: stand up","E o Spazio: alzati")
        elif str(residents.world.get("life",{}).get("phase",""))=="CHILDHOOD" and local.distance_to(Vector2(-4.5,0.6))<1.25:
            hint=GeoLang.choose("E: play with toys","E: gioca con i giocattoli")
        elif str(residents.world.get("life",{}).get("phase",""))!="CHILDHOOD" and not InteriorScene.home_fixture(local).is_empty():
            hint="E: "+_home_fixture_label(InteriorScene.home_fixture(local))
        elif local.distance_to(Vector2(0,5.6))<=3.0:
            hint=GeoLang.choose("E: leave home","E: esci di casa")
        elif local.distance_to(Vector2(3.5,-5.0))<=3.2:
            hint=GeoLang.choose("Kitchen sink: E near the tap · F: activities","Lavello: E vicino al rubinetto · F: attività")
        else:hint=GeoLang.choose("Approach an object · E: use · F: household","Avvicinati a un oggetto · E: usa · F: famiglia")
    if room.is_empty() and not home.is_empty() and not driving:
        var home_at:=Vector2(float(home["x"]),float(home["z"]))
        hint+=" · "+GeoLang.choose("Home","Casa")+": %d m · %s" % [roundi(pos.distance_to(home_at)),_home_direction(pos,home_at)]
        hint+=" · "+(GeoLang.choose("E: enter home","E: entra a casa") if pos.distance_to(home_at)<=3.5 else GeoLang.choose("H: route home","H: percorso verso casa"))
    if room.is_empty() and _near_parked_vehicle():
        hint+=" · "+(GeoLang.choose("G: enter vehicle","G: sali sul veicolo") if not bool(residents.world.get("rebirth",false)) or str(residents.world.get("life",{}).get("phase",""))=="LINKED_ADULT" else GeoLang.choose("Adult life required","Vita adulta necessaria"))
    var nearby_service:=_near_service(pos) if room.is_empty() else {}
    if not nearby_service.is_empty():
        var loc: Dictionary=nearby_service["location"]
        hint+=" · "+GeoLang.choose(str(loc["label"]),str(nearby_service.get("italian",loc["label"])))+" · "+(GeoLang.choose("E: enter","E: entra") if bool(nearby_service.get("accessible",false)) else GeoLang.choose("Closed / unavailable","Chiuso / non disponibile"))
    elif bool(residents.world.get("canEnter",false)) and room.is_empty():
        var nearest: Dictionary=residents.world.get("nearestDistrict",{})
        var nearest_label:=str(nearest.get("label",""))
        for service in residents.world.get("phone",{}).get("services",[]):
            if str(service.get("location",{}).get("id",""))==str(nearest.get("id","")):
                nearest_label=GeoLang.choose(nearest_label,str(service.get("italian",nearest_label)))
                break
        if str(nearest.get("id",""))!=str(home.get("id","")):
            hint+=" · E: "+GeoLang.pair(nearest_label) if not nearest_label.is_empty() else GeoLang.choose(" · E: enter building"," · E: entra edificio")
    if not intercom.is_empty():hint+=" · F: "+GeoLang.choose("Intercom","Citofono")+" "+intercom
    var nearby_fire=residents.world.get("fireVisual")
    if room.is_empty() and nearby_fire is Dictionary and float(nearby_fire.get("intensity",0))>0.02 and pos.distance_to(Vector2(float(nearby_fire.get("x",0)),float(nearby_fire.get("z",0))))<=280:
        hint+=" · "+GeoLang.choose("Smoke nearby: active fire","Fumo nelle vicinanze: incendio")
    if room.is_empty() and not driving:
        if seated and not terrace_seat.is_empty():hint=GeoLang.choose("F: order · E or Space: stand · T: speak","F: ordina · E o Spazio: alzati · T: parla")
        elif not _near_terrace_seat(pos).is_empty():hint+=" · "+GeoLang.choose("E: sit at terrace","E: siediti al tavolino")
    if not movement_notice.is_empty():hint=movement_notice
    if driving:
        hint=GeoLang.choose("%d km/h · W gas · S reverse/brake · A/D steer · Space brake · G exit","%d km/h · W accelera · S retromarcia/freno · A/D sterza · Spazio freno · G scendi") % roundi(drive_speed)
        if residents.action_pending or residents.drive_needs_status:hint+=" · "+GeoLang.choose("Server processing","Server in elaborazione")
    if bool(residents.world.get("confined",false)):
        var justice: Dictionary=residents.world.get("justice",{})
        var remaining:=int(justice.get("minutesRemaining",0))
        hint="%s · %02d:%02d · %dh %02dm · %s · F / T" % [GeoLang.status(str(justice.get("status","CUSTODY"))),int(residents.minute/60),residents.minute%60,int(remaining/60),remaining%60,GeoLang.yard_hint(str(justice.get("status","")),residents.world.get("actions",[]),residents.minute)]
        if residents.custody_fast_forward:
            var completed:=maxi(0,residents.custody_start_remaining-remaining)
            var percent:=int(clampf(100.0*completed/maxi(1,residents.custody_start_remaining),0.0,100.0))
            hint+="\n"+GeoLang.choose("Fast-forward · %d%% · F: options","Avanzamento rapido · %d%% · F: opzioni") % percent
            if not residents.connected:hint+="\n"+GeoLang.choose("Reconnecting; will resume automatically","Riconnessione; ripresa automatica")
        if residents.action_pending:
            hint+="\n"+GeoLang.choose("Server processing · %d s","Server in elaborazione · %d s") % int((Time.get_ticks_msec()-residents.action_started_msec)/1000.0)
    var location: String=str(room.get("label","")) if not room.is_empty() else roads.street(pos)
    status_hud.refresh(residents.world,location,hint,residents.last_message,residents.connected)
    if not room.is_empty():
        if is_instance_valid(interior_node):
            interior_node.update_work_board(residents.world.get("work",{}))
            interior_node.update_fire_board(residents.world.get("fireService",{}))
            if str(room.get("id",""))=="WORKSHOP":interior_node.sync_workshop_bays(residents.world.get("workshopBays",[]),traffic)
        hud.text=str(room.get("label",""))+" · INTERIOR / INTERNO\nWASD · E near exit · T talk · F actions · P phone · Esc menu\nDay %s · %02d:%02d · inside %s · €%s" % [residents.day,int(residents.minute/60),residents.minute%60,residents.people.size(),residents.world.get("money",0)]
        if str(room.get("id",""))=="CUSTODY":hud.text=str(room.get("label",""))+"\nWASD: walk inside cell · F: activities · T: duty desk · E: locked door"
        elif bool(residents.world.get("rebirth",false)):hud.text+="\n"+_life_summary()+" · F: life actions · E: leave home"
        if _near_office_computer() and _has_office_workspace():hud.text+="\nBorgo Digital · E: use computer"
        if _near_workshop_computer():hud.text+="\n"+GeoLang.choose("Workshop reception · E: computer","Accettazione officina · E: computer")
        if not talk_hint.is_empty():hud.text+="\n"+talk_hint
        if not movement_notice.is_empty():hud.text+="\n"+movement_notice
        if shared_mode and not residents.connected:hud.text+="\nReconnecting / Riconnessione..."
        if not residents.last_message.is_empty():hud.text+="\n"+residents.last_message
        return
    city_map.player=pos
    city_map.heading=walker.rotation.y
    city_map.district=residents.world.get("playerDistrict",{})
    street_name=roads.street(pos)
    route_status=""
    if has_destination:
        if map_route_origin.distance_to(pos)>=12.0:
            city_map.route=roads.route(pos,route_destination)
            map_route_origin=pos
        var path: PackedVector2Array=city_map.route
        if path.is_empty():
            route_status="No connected walking route"
        else:
            route_status="Walking route: %.0f m along streets" % RoadGraph.length(path)
    if has_destination and not driving:
        var navigation:=GeoLang.choose("No walking route","Nessun percorso pedonale") if city_map.route.is_empty() else GeoLang.choose("Route","Percorso")+": "+str(roundi(RoadGraph.length(city_map.route)))+" m"
        var arrival_radius: float=3.5 if not home.is_empty() and route_destination.distance_to(city_map.home_point())<1.0 else 18.0
        if pos.distance_to(route_destination)<arrival_radius:navigation=GeoLang.choose("Destination nearby","Destinazione vicina")
        status_hud.refresh(residents.world,location,hint+" · "+navigation,residents.last_message,residents.connected)
    if city_map.visible:city_map.queue_redraw()
    hud.text="VIGEVANO · "+(street_name if not street_name.is_empty() else "Geographic preview")+"\nWASD · Space jump · M map · Esc menu | chunks %s/9" % chunks.size()
    if not talk_hint.is_empty():hud.text+="\n"+talk_hint
    hud.text+="\nPosition / Posizione: %.0f, %.0f · Centro: %.0f m · M: map / mappa" % [pos.x,pos.y,pos.length()]
    if not movement_notice.is_empty():hud.text+="\n"+movement_notice
    if shared_mode and not residents.connected:hud.text+="\nReconnecting / Riconnessione..."
    if residents.connected:
        var world: Dictionary=residents.world
        var district: Dictionary=world.get("playerDistrict",{})
        var nearest: Dictionary=world.get("nearestDistrict",{})
        hud.text+="\nDay %s · %02d:%02d · residents %s · nearby %s · €%s · health %s" % [residents.day,int(residents.minute/60),residents.minute%60,residents.population,residents.people.size(),world.get("money",0),world.get("health",0)]
        hud.text+="\nCurrent: "+str(district.get("label",""))+" · E: enter "+str(nearest.get("label",""))+" · T: talk · F: actions · P: phone"
        for door in world.get("entrances",[]):
            if pos.distance_to(Vector2(float(door["x"]),float(door["z"])))<=4:
                var expected: String="SOUTH_RESIDENCES" if str(door["id"])=="3" else "NORTH_RESIDENCES"
                hud.text+="\n"+str(door["label"])+" · "+("F: known contacts / Citofono" if str(district.get("id",""))==expected else "E at residential district first / Entra nel quartiere")
        if bool(world.get("confined",false)):hud.text+="\nF: custody actions / azioni custodia"
        if bool(world.get("rebirth",false)):hud.text+="\n"+_life_summary()+" · F: travel/life"
        var phone: Dictionary=world.get("phone",{})
        var report: Dictionary=phone.get("report",{})
        for call in report.get("calls",[]):
            if str(call.get("status",""))=="RINGING":
                hud.text+="\nIncoming call: "+str(call.get("name",""))+" · P to answer"
                break
        var weather: Dictionary=world.get("weather",{})
        hud.text+="\n%s · %s · %s°C" % [weather.get("season",""),weather.get("sky",""),weather.get("temperatureC","—")]
        hud.text+="\nHunger %s · Thirst %s · %s" % [world.get("hunger",0),world.get("thirst",0),"Cycling" if world.get("cycling",false) else "Walking"]
        if residents.action_pending:hud.text+="\nJava is processing your action..."
        if not residents.last_message.is_empty():hud.text+="\n"+residents.last_message
        var saved_parking=world.get("ownedCarParking")
        if saved_parking is Dictionary:
            _sync_parked_vehicle(owned_car,saved_parking,pos,Vector3(0,0.05,0))
            owned_car.rotation.y=float(saved_parking.get("heading",0))
        else:
            _sync_parked_vehicle(owned_car,world.get("parkedCar"),pos,Vector3(2.5,0.05,0))
            owned_car.rotation.y=0.0
        if owned_car.visible:
            traffic.set_plate(owned_car,str(world.get("ownedCarPlate","")))
            var parked_fx=_traffic_effects(owned_car,"CAR")
            parked_fx.update_parts(world.get("ownedCarParts",{}))
            parked_fx.update_effects(false,false,false,0,int(world.get("carCondition",100)),not driving and room.is_empty())
        elif is_instance_valid(owned_car.get_node_or_null("RoadEffects")):
            owned_car.get_node("RoadEffects").update_effects(false,false,false,0,100,false)
        if driving:owned_car.hide()
        _sync_civilian(world.get("civilianCar"),pos)
        if driving:civilian_car.hide()
        _sync_parked_vehicle(reserve_bus,world.get("parkedBus"),pos,Vector3(0,0.05,0))
        if reserve_bus.visible:reserve_bus.rotation.y=float(world["parkedBus"].get("heading",0))
        _sync_parked_vehicle(reserve_truck,world.get("parkedTruck"),pos,Vector3(0,0.05,0))
        if reserve_truck.visible:reserve_truck.rotation.y=float(world["parkedTruck"].get("heading",0))
        _sync_parked_vehicle(reserve_scooter,world.get("parkedScooter"),pos,Vector3(0,0.05,0))
        _sync_parked_vehicle(reserve_motorcycle,world.get("parkedMotorcycle"),pos,Vector3(0,0.05,0))
        if reserve_scooter.visible:reserve_scooter.rotation.y=float(world["parkedScooter"].get("heading",0))
        if reserve_motorcycle.visible:reserve_motorcycle.rotation.y=float(world["parkedMotorcycle"].get("heading",0))
        _sync_parked_vehicle(own_scooter,world.get("ownedScooter"),pos,Vector3(0,0.05,0))
        _sync_parked_vehicle(own_motorcycle,world.get("ownedMotorcycle"),pos,Vector3(0,0.05,0))
        if driving:
            reserve_bus.hide()
            if is_instance_valid(reserve_truck):reserve_truck.hide()
            if is_instance_valid(reserve_scooter):reserve_scooter.hide()
            if is_instance_valid(reserve_motorcycle):reserve_motorcycle.hide()
            if is_instance_valid(own_scooter):own_scooter.hide()
            if is_instance_valid(own_motorcycle):own_motorcycle.hide()
            reserve_truck.hide()
        _sync_patrols(world.get("patrols",[]))
        _sync_commutes(world.get("traffic",[]))
        hud.text+="\nJava traffic: %s" % commute_models.size()
        if world.get("actions",[]).any(func(a):return str(a.get("id",""))=="local-garage-door"):
            hud.text+="\n"+GeoLang.choose("Garage · E: door · F: park/retrieve","Garage · E: porta · F: parcheggia/ritira")
        if property_scenery.missing_yard or property_scenery.missing_site:hud.text+="\nPlot visual unavailable: no clear mapped space. F actions still work."
        if driving:civilian_car.hide()
        var licenses: Array=world.get("drivingLicenses",[])
        var categories:=PackedStringArray()
        for license in licenses:
            if bool(license.get("licensed",false)):categories.append(str(license.get("category","")))
        hud.text+="\nPatente / License: "+(" · ".join(categories) if not categories.is_empty() else "None / Nessuna")
        hud.text+="\nG: enter nearby vehicle / steal parked reserve"
        if driving:hud.text+="\nW: accelerate · Space/S: brake · A/D: steer · G: exit · H: horn · L: lights · Z/X/C: signals | Road target %s km/h · Fuel %s · Condition %s" % [residents.driving.get("speedLimitKmh",36),residents.driving.get("fuel",0),residents.driving.get("condition",0)]
        for doc in world.get("vehicleDocuments",[]):
            hud.text+="\n%s · %s · RC %s d · Revisione %s d" % [doc.get("kind",""),doc.get("plate",""),doc.get("insuranceDays",0),doc.get("inspectionDays",0)]
        var duty: Dictionary=world.get("fireDuty",{})
        if str(world.get("jobId",""))=="firefighter":hud.text+="\nFire duty / Servizio: kit %s%% · %s" % [duty.get("gearCondition",0),"Assigned / In missione" if duty.get("assigned",false) else "Standby / Disponibile" if duty.get("standby",false) else "Off duty / Riposo"]
        for damaged in world.get("fireRecovery",[]):
            if str(damaged.get("id",""))==str(district.get("id","")):hud.text+="\nRestoration / Ripristino: %s%% · %s" % [damaged.get("condition",100),"Closed / Chiuso" if damaged.get("closed",false) else "Open / Aperto"]
        var ownership: Array=world.get("businessOwnership",[])
        if str(district.get("id",""))=="OFFICE" and not ownership.is_empty():
            var listings:=0
            var owned_firms:=0
            var npc_firms:=0
            for firm in ownership:
                if bool(firm.get("listed",false)):listings+=1
                if bool(firm.get("owned",false)):owned_firms+=1
                if not str(firm.get("npcOwner","")).is_empty():npc_firms+=1
            hud.text+="\nBusiness registry / Registro imprese: %s for sale · %s yours · %s NPC owned" % [listings,owned_firms,npc_firms]
        var loans: Array=world.get("businessCredit",[])
        if str(district.get("id",""))=="OFFICE" and not loans.is_empty():
            var loan_balance:=0
            var overdue:=0
            for loan in loans:
                loan_balance+=int(loan.get("balance",0))
                if int(loan.get("missedDays",0))>0:overdue+=1
            hud.text+="\nBusiness loans / Prestiti: €%s outstanding · %s overdue" % [loan_balance,overdue]
        var firms: Array=world.get("businessSolvency",[])
        if str(district.get("id","")) in ["OFFICE","FACTORY","MARKET"] and not firms.is_empty():
            var suspended_count:=0
            var arrears:=0
            for firm in firms:
                if bool(firm.get("suspended",false)):suspended_count+=1
                arrears+=int(firm.get("arrears",0))
            if suspended_count>0 or arrears>0:hud.text+="\nCompanies / Imprese: %s suspended · €%s wage arrears" % [suspended_count,arrears]
        var business_insurance: Dictionary=world.get("businessInsurance",{})
        if str(district.get("id",""))=="OFFICE" and int(business_insurance.get("businesses",0))>0:hud.text+="\nBusiness cover / Imprese: %s/%s · €%s pending" % [business_insurance.get("insured",0),business_insurance.get("businesses",0),business_insurance.get("pending",0)]
        var insurer: Dictionary=world.get("householdInsurance",{})
        if str(district.get("id",""))=="OFFICE" and int(insurer.get("agents",0))>0:hud.text+="\nInsurance / Assicurazioni: %s/%s homes · %s agents · €%s claims" % [insurer.get("insured",0),insurer.get("households",0),insurer.get("onDuty",0),insurer.get("pending",0)]
        var insurance: Dictionary=world.get("homeInsurance",{})
        if bool(insurance.get("owned",false)) or int(insurance.get("pending",0))>0:hud.text+="\nHome insurance / Assicurazione: %s days · €%s pending" % [insurance.get("days",0),insurance.get("pending",0)]
        var housing: Dictionary=world.get("fireHousing",{})
        if int(housing.get("accommodated",0))+int(housing.get("waiting",0))>0:hud.text+="\nTemporary shelter / Alloggio: %s/%s assigned · %s waiting" % [housing.get("accommodated",0),housing.get("capacity",24),housing.get("waiting",0)]
        var fire: Dictionary=world.get("fireService",{})
        if str(fire.get("status","NONE"))!="NONE":hud.text+="\nFire / Incendio: %s · %s · %s min · Crew %s" % [fire.get("district",""),fire.get("status",""),fire.get("minutesRemaining",0),fire.get("assigned",0)]
        if int(fire.get("evacuating",0))>0:hud.text+="\nEvacuation / Evacuazione: %s people · %s at safe locations" % [fire.get("evacuating",0),fire.get("sheltered",0)]
        var ambulance: Dictionary=world.get("ambulance",{})
        if str(ambulance.get("status",""))=="EN_ROUTE":hud.text+="\nAmbulance / Ambulanza: %s min · Stay in district" % ambulance.get("minutesRemaining",0)
        elif str(ambulance.get("status",""))=="ARRIVED":hud.text+="\nAmbulance arrived / Arrivata · F to board near district marker"
        var tow: Dictionary=world.get("towService",{})
        if not str(tow.get("kind","")).is_empty():hud.text+="\nRecovery / Carro attrezzi: %s · %s min to workshop" % [tow.get("kind",""),tow.get("minutesRemaining",0)]
        var accidents: Dictionary=world.get("roadAccidents",{})
        if int(accidents.get("accidents",0))>0:hud.text+="\nAccidents / Incidenti: %s · Insurance paid €%s · Health %s" % [accidents.get("accidents",0),accidents.get("compensation",0),world.get("health",0)]
        var road_police: Dictionary=world.get("roadPolice",{})
        if int(road_police.get("outstanding",0))>0:hud.text+="\nTraffic fines / Multe: €%s · F at municipal office" % road_police["outstanding"]
        var justice: Dictionary=world.get("justice",{})
        if str(justice.get("status",""))=="REPORTED":hud.text+="\nPolice report · possible detention in %s game min" % justice.get("minutesRemaining",0)
        _sync_parked_vehicle(parked_bike,world.get("parkedBicycle"),pos,Vector3(-2,0.05,0))
    elif shared_mode:
        district_sign.hide()
        owned_car.hide()
        civilian_car.hide()
        reserve_bus.hide()
        if is_instance_valid(reserve_truck):reserve_truck.hide()
        if is_instance_valid(reserve_scooter):reserve_scooter.hide()
        if is_instance_valid(reserve_motorcycle):reserve_motorcycle.hide()
        if is_instance_valid(own_scooter):own_scooter.hide()
        if is_instance_valid(own_motorcycle):own_motorcycle.hide()
        _sync_patrols([])
        _sync_commutes([])
        parked_bike.hide()
        hud.text+="\nConnecting to shared Java world..."
    else:
        hud.text+="\nLocal traffic: %s cars · %s pedestrians (preview)" % [traffic.count("drive"),traffic.count("walk")]
    if not route_status.is_empty():hud.text+="\n"+route_status

func _drive_pose(pose: Dictionary) -> void:
    if str(pose.get("message","")).begins_with("Collision:"):
        impact_flash=1.0
        drive_audio.collision()
        residents.alert_near(Vector2(walker.position.x,walker.position.z),15.0,true)
    var was_driving:=driving
    driving=bool(pose.get("active",false))
    driving_body.visible=driving
    if not driving:rider_body.hide()
    if driving:
        driving_bus=str(pose.get("vehicleKind","CAR"))=="BUS"
        driving_truck=str(pose.get("vehicleKind","CAR"))=="TRUCK"
        var kind:=str(pose.get("vehicleKind","CAR"))
        driving_light=kind if kind in ["SCOOTER","MOTORCYCLE"] else ""
        driving_body.visible=driving_light.is_empty()
        rider_body.visible=not driving_light.is_empty()
        if not was_driving and rider_body.visible:_build_rider(kind=="SCOOTER")
        driving_body.scale=Vector3(1.40,1.55,1.30) if driving_bus or driving_truck else Vector3.ONE
        server_drive_speed=float(pose.get("speedKmh",0))
        drive_roll=float(pose.get("roll",0))
        drive_pitch=float(pose.get("pitch",0))
        drive_steering=float(pose.get("steering",0))
        var suspension: Dictionary=pose.get("suspension",{})
        drive_heave_target=float(suspension.get("heave",0.0))
        var now:=Time.get_ticks_msec()
        var next_goal:=_parking_pose(float(pose["x"]),float(pose["z"]))
        var pose_gap:=now-drive_last_pose_msec
        var message:=str(pose.get("message",""))
        # Server caps simulation time after stalls. Never extrapolate beyond
        # an acknowledged pose: doing so produces repeated backward corrections.
        var next_heading:=float(pose.get("heading",0))
        var changed:=next_goal.distance_squared_to(drive_goal)>.000001 or absf(angle_difference(drive_heading,next_heading))>.0001
        var sample_duration:=clampf(float(pose_gap)/1000.0,.07,.45) if drive_last_pose_msec>0 else .12
        if was_driving and pose_gap>350:
            print("Drive pose gap: ",pose_gap," ms kind=",kind," speed_kmh=",server_drive_speed," correction_m=",walker.position.distance_to(next_goal)," message=",message)
        drive_last_pose_msec=now
        if changed or not was_driving:
            drive_blend_start=walker.position
            drive_blend_yaw=walker.rotation.y
            drive_blend_seconds=sample_duration
            drive_blend=0.0
            drive_goal=next_goal
            drive_heading=next_heading
        if not was_driving:
            if not pending_occupied_car.is_empty() and bool(pose.get("stolen",false)):
                if commute_models.has(pending_occupied_car):
                    var taken: Node3D=commute_models[pending_occupied_car]
                    taken.queue_free()
                    commute_models.erase(pending_occupied_car)
                    commute_goals.erase(pending_occupied_car)
                    commute_motion.erase(pending_occupied_car)
                pending_occupied_car=""
            requested_turn=0
            walker.rotation.y=drive_heading
            head.rotation=Vector3.ZERO
            drive_speed=0.0
            walker.position=drive_goal
            drive_blend=1.0
            drive_blend_start=drive_goal
            drive_blend_yaw=drive_heading
            drive_exit_pending=false
            drive_entry_animation=0.0 if not driving_light.is_empty() else 0.72
            drive_door_wait=0.0
            drive_heave=0.0
            driving_body.position=walker.position-Vector3(0,1.0,0)
            driving_body.rotation.y=drive_heading
            owned_car.hide()
            civilian_car.hide()
            reserve_bus.hide()
            if is_instance_valid(reserve_truck):reserve_truck.hide()
            if is_instance_valid(reserve_scooter):reserve_scooter.hide()
            if is_instance_valid(reserve_motorcycle):reserve_motorcycle.hide()
            if is_instance_valid(own_scooter):own_scooter.hide()
            if is_instance_valid(own_motorcycle):own_motorcycle.hide()
    elif was_driving:
        _reset_driving_view()
        walker.position=_parking_pose(float(pose["x"]),float(pose["z"]))
        walker.velocity=Vector3.ZERO
        _stream()

func _build_rider(scooter: bool) -> void:
    for child in rider_body.get_children():
        rider_body.remove_child(child)
        child.queue_free()
    rider_body.add_child(traffic._two_wheeler(scooter))
    rider_speed=Label3D.new()
    rider_speed.position=Vector3(0,1.20,-0.46)
    rider_speed.font_size=40
    rider_speed.pixel_size=0.0015
    rider_speed.modulate=Color("#b6e7cf")
    rider_speed.text="00 km/h"
    rider_body.add_child(rider_speed)

func _reset_driving_view() -> void:
    driving_bus=false
    driving_truck=false
    driving_light=""
    rider_body.hide()
    driving_body.scale=Vector3.ONE
    head.position=Vector3(0,0.65,0)
    head.rotation=Vector3.ZERO
    linked_age=-999 # next walking frame restores the age-specific camera
    drive_speed=0.0
    server_drive_speed=0.0
    drive_exit_pending=false
    drive_entry_animation=0.0
    drive_door_wait=0.0
    drive_heave=0.0
    drive_heave_target=0.0
    driving_body.update_door(0.0,1.0)
    drive_indicator=0
    driving_effects.update_effects(false,false,false,0,100,false)
    drive_last_pose_msec=0
    drive_roll=0.0
    drive_pitch=0.0
    drive_steering=0.0
    driving_body.rotation.x=0.0
    driving_body.rotation.z=0.0
    walker.rotation.x=0.0
    walker.rotation.z=0.0
    drive_audio.update_drive(false,0,false,0)

# Keep rendering within the last confirmed segment even if a frame arrives late.
static func drive_interpolated_position(from: Vector3,to: Vector3,progress: float) -> Vector3:
    return from.lerp(to,clampf(progress,0.0,1.0))

func _drive_frame(delta: float) -> void:
    if residents.drive_needs_status or not residents.connected:
        drive_timer+=delta
        if drive_timer>=0.75 and not residents.action_pending:
            drive_timer=0.0
            residents.drive_command("status",Vector2(drive_goal.x,drive_goal.z))
            _update_navigation()
        drive_audio.update_drive(false,0,false,delta)
        return
    if not residents.connected or bool(residents.world.get("confined",false)) or not bool(residents.world.get("alive",true)):
        if not residents.connected:
            drive_audio.update_drive(false,0,false,delta)
            return # freeze until authoritative state is available again
        driving=false
        driving_body.hide()
        _reset_driving_view()
        var location: Dictionary=residents.world.get("playerDistrict",{})
        if not location.is_empty():_sync_spawn(Vector2(float(location["x"]),float(location["z"])))
        return
    if drive_blend<1.0:
        drive_blend=minf(1.0,drive_blend+delta/drive_blend_seconds)
        walker.position=drive_interpolated_position(drive_blend_start,drive_goal,drive_blend)
        walker.rotation.y=lerp_angle(drive_blend_yaw,drive_heading,drive_blend)
    drive_heave=lerpf(drive_heave,drive_heave_target,minf(1.0,delta*12.0))
    driving_body.position=walker.position-Vector3(0,1.0-drive_heave,0)
    head.position.y+=drive_heave
    drive_entry_animation=maxf(0.0,drive_entry_animation-delta)
    if driving_light.is_empty():
        var opening: bool=drive_exit_pending or drive_entry_animation>0.30
        driving_body.update_door(1.0 if opening else 0.0,delta)
        var entry_offset: float=smoothstep(0.0,.72,drive_entry_animation)
        head.position.x-=entry_offset*.42
        head.position.y+=entry_offset*.22
        if drive_exit_pending:drive_door_wait=maxf(0.0,drive_door_wait-delta)
    driving_body.rotation.y=walker.rotation.y
    var forward:=Vector2(-sin(walker.rotation.y),-cos(walker.rotation.y))
    var center:=Vector2(walker.position.x,walker.position.z)
    var grade:=atan2(property_scenery.parking_height(center+forward)-property_scenery.parking_height(center-forward),2.0)
    driving_body.rotation.x=lerpf(driving_body.rotation.x,drive_pitch+grade,minf(1.0,delta*8.0))
    driving_body.rotation.z=lerpf(driving_body.rotation.z,drive_roll,minf(1.0,delta*8.0))
    head.rotation.z=lerpf(head.rotation.z,drive_roll*0.65,minf(1.0,delta*8.0))
    drive_speed=lerpf(drive_speed,server_drive_speed,minf(delta*5.0,1.0))
    drive_audio.update_drive(true,absf(drive_speed),Input.is_physical_key_pressed(KEY_W),delta)
    var steering_input:=float(Input.is_physical_key_pressed(KEY_D) or Input.is_physical_key_pressed(KEY_RIGHT))-float(Input.is_physical_key_pressed(KEY_A) or Input.is_physical_key_pressed(KEY_LEFT))
    driving_body.update_instruments(drive_speed,drive_steering,delta)
    var lights: bool=headlight_mode==1 or (headlight_mode==0 and automatic_lights)
    for beam in headlamps:beam.visible=lights
    var brake_pressed: bool=Input.is_physical_key_pressed(KEY_SPACE) or Input.is_physical_key_pressed(KEY_SHIFT) or (drive_speed>0.1 and (Input.is_physical_key_pressed(KEY_S) or Input.is_physical_key_pressed(KEY_DOWN)))
    driving_effects.update_effects(lights,brake_pressed,drive_speed<-.1,drive_indicator,int(residents.driving.get("condition",100)))
    driving_body.update_signals(lights,drive_indicator,int(residents.driving.get("condition",100)))
    var parts: Dictionary=residents.driving.get("parts",{})
    driving_body.update_parts(parts)
    if not driving_light.is_empty():
        rider_body.position=walker.position-Vector3(0,1.0,0)
        rider_body.rotation.y=walker.rotation.y
        rider_body.rotation.z=lerpf(rider_body.rotation.z,drive_roll*1.6,minf(1.0,delta*5.0))
        if is_instance_valid(rider_speed):rider_speed.text="%02d km/h" % roundi(drive_speed)
    _stream()
    drive_timer+=delta
    var input_active: bool=Input.is_physical_key_pressed(KEY_W) or Input.is_physical_key_pressed(KEY_S) or Input.is_physical_key_pressed(KEY_A) or Input.is_physical_key_pressed(KEY_D) or Input.is_physical_key_pressed(KEY_UP) or Input.is_physical_key_pressed(KEY_DOWN) or Input.is_physical_key_pressed(KEY_LEFT) or Input.is_physical_key_pressed(KEY_RIGHT) or Input.is_physical_key_pressed(KEY_SPACE) or Input.is_physical_key_pressed(KEY_SHIFT)
    var command_interval: float=0.10 if input_active or absf(server_drive_speed)>0.01 or drive_exit_pending else 0.35
    if drive_timer>=command_interval and not residents.action_pending:
        drive_timer=0
        if drive_exit_pending:
            if absf(server_drive_speed)>1.75:
                residents.drive_command("brake",Vector2(drive_goal.x,drive_goal.z))
                return
            if drive_door_wait>0.0:return
            residents.drive_command("exit",Vector2(drive_goal.x,drive_goal.z))
            return
        if drive_entry_animation>0.0:return
        var braking:=Input.is_physical_key_pressed(KEY_SPACE)
        var reversing:=Input.is_physical_key_pressed(KEY_S) or Input.is_physical_key_pressed(KEY_DOWN)
        var handbrake:=Input.is_physical_key_pressed(KEY_SHIFT)
        var accelerating:=Input.is_physical_key_pressed(KEY_W) or Input.is_physical_key_pressed(KEY_UP)
        if not residents.action_pending:
            var turn:=0
            if Input.is_physical_key_pressed(KEY_A) or Input.is_physical_key_pressed(KEY_LEFT):turn=-1
            elif Input.is_physical_key_pressed(KEY_D) or Input.is_physical_key_pressed(KEY_RIGHT):turn=1
            var command: String="handbrake" if handbrake else ("brake" if braking else ("reverse" if reversing else ("step" if accelerating else "coast")))
            residents.drive_command(command,Vector2(drive_goal.x,drive_goal.z),turn)
            if residents.action_pending:requested_turn=0
        _update_navigation()

func _sync_civilian(record,pos: Vector2) -> void:
    if not record is Dictionary:
        civilian_car.hide()
        var collider:=civilian_car.get_node_or_null("VehicleCollider") as StaticBody3D
        if collider!=null:collider.collision_layer=0
        return
    var id:=str(record.get("id",""))
    if id!=civilian_id:
        civilian_id=id
        civilian_car.hide()
        _vehicle_shape(civilian_car,"CAR",false)
        civilian_car.queue_free()
        var palette: Array[Color]=[Color("#9b403d"),Color("#456b89"),Color("#d0ccc0"),Color("#64696b"),Color("#73805a")]
        civilian_car=traffic._car(palette[posmod(id.hash(),palette.size())])
        add_child(civilian_car)
    _sync_parked_vehicle(civilian_car,record,pos,Vector3(0,0.05,0))
    civilian_car.rotation.y=float(record.get("heading",0))

const EmergencySound=preload("res://scripts/EmergencyAudio.gd")

func _near_occupied_car(pos: Vector2) -> String:
    var best: String=""
    var best_score: float=INF
    var facing:=Vector2(-walker.basis.z.x,-walker.basis.z.z).normalized()
    for id in commute_models:
        if not str(id).begins_with("npc-car-") or not commute_motion.has(id):continue
        var car: Node3D=commute_models[id]
        if not car.visible:continue
        var offset:=Vector2(car.position.x,car.position.z)-pos
        var distance:=offset.length()
        if distance>4.5:continue
        var alignment:=facing.dot(offset.normalized()) if distance>0.1 else 1.0
        if alignment<0.15:continue
        var score:=distance+(1.0-alignment)*2.0
        if score<best_score:
            best_score=score
            best=str(id)
    return best

func _sync_commutes(records: Array) -> void:
    var seen: Dictionary={}
    for record in records:
        var id:=str(record.get("id",""))
        var goal:=Vector3(float(record["x"]),0.05,float(record["z"]))
        seen[id]=true
        if not commute_models.has(id):
            var car: Node3D
            if str(record.get("kind",""))=="FIRE":
                car=traffic._fire_engine()
            elif str(record.get("kind",""))=="AMBULANCE":
                car=traffic._ambulance()
            elif str(record.get("kind",""))=="BUS":
                car=traffic._bus()
            elif str(record.get("kind",""))=="TRUCK":
                car=traffic._truck()
            else:
                var palette: Array[Color]=[Color("#9b403d"),Color("#456b89"),Color("#d0ccc0"),Color("#64696b"),Color("#73805a")]
                car=traffic._car(palette[posmod(id.hash(),palette.size())])
            add_child(car)
            car.position=goal
            commute_models[id]=car
        traffic.set_plate(commute_models[id],str(record.get("plate","")),str(record.get("kind","CAR")))
        var kind:=str(record.get("kind","CAR"))
        var responding:=kind in ["AMBULANCE","FIRE"] and not str(record.get("trip","")).ends_with(":arrived")
        commute_goals[id]={"point":goal,"heading":float(record.get("heading",0)),"kind":kind,"responding":responding,"trip":str(record.get("trip",""))}
        _vehicle_shape(commute_models[id],kind,room.is_empty())
        var fx=_traffic_effects(commute_models[id],kind)
        fx.last_condition=int(record.get("condition",100))
        fx.update_parts(record.get("parts",{}))
        if kind in ["AMBULANCE","FIRE"]:EmergencySound.update(commute_models[id],kind,responding)
        if record.get("route",[]).size()>=2:
            if not commute_motion.has(id) or commute_motion[id].trip!=str(record.get("trip","")):
                var motion=CommuteMotion.new()
                motion.configure(record,commute_signal_points)
                commute_motion[id]=motion
                var pos: Vector2=motion.at()
                commute_models[id].position=Vector3(pos.x,0.05,pos.y)
            commute_motion[id].set_target(float(record.get("distance",0)))
        else:commute_motion.erase(id)
    for id in commute_models.keys():
        if not seen.has(id):
            var obsolete: Node3D=commute_models[id]
            obsolete.hide()
            _vehicle_shape(obsolete,str(commute_goals.get(id,{}).get("kind","CAR")),false)
            obsolete.queue_free()
            commute_models.erase(id)
            commute_goals.erase(id)
            commute_motion.erase(id)

# Colliders belong to rendered vehicle instances, including parked vehicles.
# Traffic yields locally to the first-person player instead of ghosting through.
func _vehicle_shape(car: Node3D,kind: String,active: bool=true) -> void:
    var body:=car.get_node_or_null("VehicleCollider") as StaticBody3D
    if body==null:
        body=StaticBody3D.new()
        body.name="VehicleCollider"
        body.collision_layer=1
        body.collision_mask=0
        var shape_node:=CollisionShape3D.new()
        var shape:=BoxShape3D.new()
        var large:=kind in ["BUS","TRUCK","FIRE"]
        var light:=kind in ["SCOOTER","MOTORCYCLE","BICYCLE"]
        shape.size=Vector3(2.35,2.5,7.2) if large else (Vector3(0.75,1.1,1.8) if light else Vector3(1.7,1.35,3.7))
        shape_node.shape=shape
        shape_node.position.y=shape.size.y*0.5+0.08
        body.add_child(shape_node)
        car.add_child(body)
    body.collision_layer=1 if active else 0

func _yield_distance(car: Node3D,dir: Vector2,amount: float,kind: String) -> float:
    if driving or not room.is_empty() or dir.length_squared()<0.001:return amount
    var center:=Vector2(car.position.x,car.position.z)
    var person:=Vector2(walker.position.x,walker.position.z)
    var offset:=person-center
    var large:=kind in ["BUS","TRUCK","FIRE"]
    var half_length:=3.6 if large else 1.9
    var half_width:=1.2 if large else 0.9
    var ahead:=offset.dot(dir)
    if absf(offset.cross(dir))<=half_width+0.65 and ahead>=-0.1 and ahead<=half_length+amount+2.0:
        return minf(amount,maxf(0.0,ahead-half_length-1.0))
    return amount

func _traffic_effects(car: Node3D,kind: String):
    var fx=car.get_node_or_null("RoadEffects")
    if fx==null:
        fx=VehicleEffects.new()
        fx.name="RoadEffects"
        car.add_child(fx)
        fx.configure(kind)
    return fx

func _animate_commutes(delta: float) -> void:
    for id in commute_models:
        var car: Node3D=commute_models[id]
        var goal: Dictionary=commute_goals[id]
        var before: Vector3=car.position
        var old_yaw: float=car.rotation.y
        if str(goal.get("kind","")) in ["AMBULANCE","FIRE"]:
            var phase:=int(Time.get_ticks_msec()/180.0)%4
            car.get_node("BeaconL").visible=phase==0
            car.get_node("BeaconR").visible=phase==2
            car.get_node("EmergencyLight").visible=phase==0 or phase==2
        if commute_motion.has(id):
            var motion=commute_motion[id]
            var dir: Vector2=motion.direction()
            var pos: Vector2=motion.at()
            var gap:=12.0*delta
            # Keep a queue on the road rather than passing through stopped cars.
            for other_id in commute_models:
                if other_id==id:continue
                var other: Node3D=commute_models[other_id]
                var offset:=Vector2(other.position.x,other.position.z)-pos
                var ahead:=offset.dot(dir)
                if ahead>0.1 and ahead<9.0 and absf(offset.cross(dir))<1.6:
                    gap=minf(gap,maxf(0.0,ahead-5.5))
            gap=_yield_distance(car,dir,gap,str(goal.get("kind","CAR")))
            motion.advance(gap,Signals.seconds())
            var at: Vector2=motion.at()
            var heading: Vector2=motion.direction()
            car.position=Vector3(at.x,0.05,at.y)
            car.rotation.y=lerp_angle(car.rotation.y,atan2(-heading.x,-heading.y),minf(1.0,delta*5.0))
        else:
            var target: Vector3=goal["point"]
            var heading2:=Vector2(target.x-car.position.x,target.z-car.position.z).normalized()
            car.position=car.position.move_toward(target,_yield_distance(car,heading2,delta*12.0,str(goal.get("kind","CAR"))))
            car.rotation.y=lerp_angle(car.rotation.y,float(goal["heading"]),minf(1.0,delta*5.0))
        var distance: float=before.distance_to(car.position)
        var speed: float=distance/maxf(delta,.001)
        var previous_speed: float=float(car.get_meta("road_speed",speed))
        car.set_meta("road_speed",speed)
        var turn: float=wrapf(car.rotation.y-old_yaw,-PI,PI)
        var wheel_steer: float=clampf(atan2(turn*2.65,maxf(distance,.03)),-.48,.48)
        RollingModels.roll_tree(car,distance,.36,wheel_steer)
        var fx=_traffic_effects(car,str(goal.get("kind","CAR")))
        var indicator: int=-1 if turn>.025 else (1 if turn<-.025 else 0)
        fx.update_effects(automatic_lights,speed<.1 or previous_speed-speed>delta*3.0,false,indicator,fx.last_condition,room.is_empty())

func _sync_patrols(records: Array) -> void:
    var seen: Dictionary={}
    for record in records:
        var id:=str(record.get("id",""))
        var goal:=Vector3(float(record["x"]),0.05,float(record["z"]))
        seen[id]=true
        if not patrol_models.has(id):
            var car: Node3D=traffic._car(Color("#254a84"),false)
            add_child(car)
            traffic._box(car,Vector3(1.60,0.13,2.6),Vector3(0,0.96,0),Color("#d9e3ec"))
            var lamp: MeshInstance3D=traffic._box(car,Vector3(0.9,0.17,0.26),Vector3(0,1.61,0),Color("#3688ee"))
            lamp.name="Beacon"
            car.position=goal
            patrol_models[id]=car
        patrol_goals[id]={"point":goal,"heading":float(record.get("heading",0)),"responding":bool(record.get("responding",false))}
        _vehicle_shape(patrol_models[id],"CAR",room.is_empty())
        EmergencySound.update(patrol_models[id],"POLICE",bool(record.get("responding",false)))
    for id in patrol_models.keys():
        if not seen.has(id):
            patrol_models[id].queue_free()
            patrol_models.erase(id)
            patrol_goals.erase(id)

func _animate_patrols(delta: float) -> void:
    for id in patrol_models:
        var car: Node3D=patrol_models[id]
        var goal: Dictionary=patrol_goals[id]
        var target: Vector3=goal["point"]
        var heading2:=Vector2(target.x-car.position.x,target.z-car.position.z).normalized()
        car.position=car.position.move_toward(target,_yield_distance(car,heading2,delta*9.0,"CAR"))
        car.rotation.y=lerp_angle(car.rotation.y,float(goal["heading"]),minf(1.0,delta*5.0))
        car.get_node("Beacon").visible=not bool(goal["responding"]) or (Time.get_ticks_msec()/250)%2==0

func _build_bicycle_marker(node: Node3D) -> void:
    # Lightweight parked bicycle silhouette, not a physics vehicle.
    for z in [-0.55,0.55]:
        var wheel:=MeshInstance3D.new()
        var mesh:=TorusMesh.new()
        mesh.inner_radius=0.25
        mesh.outer_radius=0.32
        wheel.mesh=mesh
        wheel.rotation.z=PI/2
        wheel.position=Vector3(0,0.33,z)
        node.add_child(wheel)
    traffic._box(node,Vector3(0.10,0.12,1.0),Vector3(0,0.63,0),Color("#50705e"))
    traffic._box(node,Vector3(0.3,0.08,0.25),Vector3(0,0.90,0.25),Color("#353535"))

func _sync_parked_vehicle(node: Node3D,record,pos: Vector2,offset: Vector3) -> void:
    if not record is Dictionary:
        node.hide()
        var collider:=node.get_node_or_null("VehicleCollider") as StaticBody3D
        if collider!=null:collider.collision_layer=0
        return
    var location:=Vector2(float(record["x"]),float(record["z"]))
    node.visible=pos.distance_to(location)<=110
    var level: float=property_scenery.parking_height(location) if node==owned_car else 0.0
    node.position=Vector3(location.x,level,location.y)+offset
    node.rotation.y=float(record.get("heading",0))
    var id:=str(record.get("id",""))
    var kind: String="BUS" if id=="municipal-reserve-bus" else ("TRUCK" if id=="freight-reserve-truck" else ("SCOOTER" if id.ends_with("scooter") else ("MOTORCYCLE" if id.ends_with("motorcycle") else "CAR")))
    _vehicle_shape(node,"BICYCLE" if node==parked_bike else kind,node.visible and room.is_empty() and not driving)
    if node.visible:traffic.set_plate(node,str(record.get("plate","")),kind)

func _close_phone() -> void:
    phone_panel.hide()
    Input.mouse_mode=Input.MOUSE_MODE_CAPTURED

func _phone_action(id: String) -> void:
    residents.perform(id,Vector2(walker.position.x,walker.position.z))

func _phone_route(point: Vector2) -> void:
    _close_phone()
    _select_destination(point)
    if room.is_empty():
        _show_city_map()

func _life_summary() -> String:
    var life: Dictionary=residents.world.get("life",{})
    if str(life.get("phase",""))=="CHOICE":return "Awaiting a new life / In attesa di una nuova vita"
    return "%s · age %s · %s · school days %s" % [life.get("name",""),life.get("age",0),life.get("activity",""),life.get("schoolDays",0)]

func _has_office_workspace() -> bool:
    if residents.world.get("work",{}).get("workspace") is Dictionary:return true
    for firm in residents.world.get("businessOwnership",[]):
        if bool(firm.get("owned",false)):return true
    return false

func _workshop_part_name(id: String) -> String:
    match id:
        "engine":return GeoLang.choose("Engine","Motore")
        "gearbox":return GeoLang.choose("Gearbox","Cambio")
        "brakes":return GeoLang.choose("Brakes","Freni")
        "suspension":return GeoLang.choose("Suspension","Sospensioni")
        "battery":return GeoLang.choose("Battery","Batteria")
        "electronics":return GeoLang.choose("Electronics","Elettronica")
        _:return GeoLang.choose("General service","Manutenzione")

func _near_workshop_computer() -> bool:
    if str(room.get("id",""))!="WORKSHOP" or not residents.connected:return false
    var at:=Vector2(walker.position.x,walker.position.z)-room_exit
    # Approach the existing central counter from the front, not through it.
    return at.distance_to(Vector2(0,-2.55))<=1.55

func _open_workshop_computer() -> void:
    for child in action_list.get_children():
        action_list.remove_child(child)
        child.queue_free()
    WorkPanel.label(action_list,GeoLang.choose("Workshop · reception terminal","Officina · terminale accettazione"))
    var report=residents.world.get("workshopBusiness")
    if report is Dictionary:
        WorkPanel.label(action_list,GeoLang.choose("Cash / shared spare parts","Cassa / ricambi condivisi")+" · €%s / %s" % [report.get("cash",0),report.get("spareParts",0)])
        var days: Array=[]
        if report.get("today") is Dictionary:days.append(report["today"])
        days.append_array(report.get("history",[]))
        for day in days:
            WorkPanel.label(action_list,GeoLang.choose("Day %s · receipts €%s · parts purchases €%s","Giorno %s · incassi €%s · acquisti ricambi €%s") % [day.get("day",0),day.get("receipts",0),day.get("partsCost",0)])
            WorkPanel.label(action_list,GeoLang.choose("Completed %s · parts bought %s · parts used %s","Riparazioni %s · ricambi acquistati %s · utilizzati %s") % [day.get("repairs",0),day.get("partsBought",0),day.get("partsUsed",0)])
        WorkPanel.label(action_list,GeoLang.choose("Component stock / service price","Ricambi specifici / prezzo intervento"))
        for part in report.get("components",[]):
            WorkPanel.label(action_list,"%s · %s · €%s / %s min" % [_workshop_part_name(str(part.get("id",""))),part.get("workshop",0),part.get("price",0),part.get("minutes",0)])
    else:WorkPanel.label(action_list,GeoLang.choose("Report unavailable","Rendiconto non disponibile"))
    WorkPanel.label(action_list,GeoLang.choose("Active jobs · inspection","Lavori in corso · diagnosi"))
    var bays: Array=residents.world.get("workshopBays",[])
    for index in range(2):
        var bay: Dictionary={}
        for candidate in bays:
            if int(candidate.get("index",-1))==index:bay=candidate
        if bay.is_empty():
            WorkPanel.label(action_list,"BOX %s · LIBERO" % (index+1))
            continue
        WorkPanel.label(action_list,"BOX %s · %s · %s" % [index+1,bay.get("plate",""),bay.get("mechanicName","")])
        WorkPanel.label(action_list,GeoLang.choose("Condition %s%% · repair %s/%s min","Condizione %s%% · riparazione %s/%s min") % [bay.get("condition",0),bay.get("minutes",0),bay.get("duration",30)])
        WorkPanel.label(action_list,_workshop_part_name(str(bay.get("operation","service")))+" · €"+str(bay.get("price",15)))
        var damage=bay.get("damage")
        if damage is Dictionary:
            WorkPanel.label(action_list,GeoLang.choose("Body damage: front %s · rear %s · left %s · right %s","Danni carrozzeria: ant. %s · post. %s · sx %s · dx %s") % [damage.get("front",0),damage.get("rear",0),damage.get("left",0),damage.get("right",0)])
            WorkPanel.label(action_list,GeoLang.choose("Wear: engine %s%% · gearbox %s%% · brakes %s%%","Usura: motore %s%% · cambio %s%% · freni %s%%") % [damage.get("engine",0),damage.get("gearbox",0),damage.get("brakes",0)])
            WorkPanel.label(action_list,GeoLang.choose("Suspension %s%% · battery %s%% · electronics %s%%","Sospensioni %s%% · batteria %s%% · elettronica %s%%") % [damage.get("suspension",0),damage.get("battery",0),damage.get("electronics",0)])
            var damaged_tires:=0
            var mask:=int(damage.get("tires",0))
            for wheel in range(4):
                if (mask & (1<<wheel))!=0:damaged_tires+=1
            WorkPanel.label(action_list,GeoLang.choose("Damaged tires %s/4 · glass damage %s","Pneumatici danneggiati %s/4 · danni vetri %s") % [damaged_tires,damage.get("glass",0)])
        else:WorkPanel.label(action_list,GeoLang.choose("Component inspection unavailable","Diagnosi componenti non disponibile"))
    WorkPanel.label(action_list,GeoLang.choose("Parts counter / self-service","Banco ricambi / fai da te"))
    for action in residents.world.get("actions",[]):
        var id:=str(action.get("id",""))
        if id.begins_with("local-auto-"):_add_custody_button(id,str(action.get("label",id)))
    WorkPanel.label(action_list,GeoLang.choose("Vehicle receipts only; not a full profit statement.","Solo incassi veicoli; non è un bilancio completo."))
    var close:=Button.new()
    close.text=GeoLang.choose("Close","Chiudi")
    close.pressed.connect(func():
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
    action_list.add_child(close)
    _reset_action_scroll()
    actions_panel.show()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE

func _near_office_computer() -> bool:
    if str(room.get("id",""))!="OFFICE":return false
    var at:=Vector2(walker.position.x,walker.position.z)-room_exit
    return minf(at.distance_to(Vector2(-4,4.1)),at.distance_to(Vector2(4,4.1)))<=2.0

func _grocery_contents(show_home: bool) -> void:
    var groceries=residents.world.get("groceries")
    if not groceries is Dictionary:
        WorkPanel.label(action_list,GeoLang.choose("Bag unavailable","Borsa non disponibile"))
        return
    WorkPanel.label(action_list,GeoLang.choose("Bag","Borsa")+" · %s/%s" % [groceries.get("used",0),groceries.get("capacity",12)])
    for item in groceries.get("bag",[]):
        WorkPanel.label(action_list,GeoLang.pair(str(item.get("name","")))+" ×"+str(item.get("count",0)))
    if groceries.get("bag",[]).is_empty():WorkPanel.label(action_list,GeoLang.choose("Empty","Vuota"))
    if show_home:
        WorkPanel.label(action_list,GeoLang.choose("Fridge and pantry","Frigo e dispensa"))
        for item in groceries.get("fridge",[]):
            WorkPanel.label(action_list,GeoLang.pair(str(item.get("name","")))+" ×"+str(item.get("count",0)))
        if groceries.get("fridge",[]).is_empty():WorkPanel.label(action_list,GeoLang.choose("Empty","Vuoti"))

func _open_groceries() -> void:
    for child in action_list.get_children():
        action_list.remove_child(child)
        child.queue_free()
    var heading:=Label.new()
    heading.text=GeoLang.choose("My grocery bag · K","La mia borsa · K")
    heading.add_theme_font_size_override("font_size",20)
    action_list.add_child(heading)
    var home: bool=str(room.get("id",""))=="HOME" and InteriorScene.home_fixture(Vector2(walker.position.x,walker.position.z)-room_exit)=="fridge"
    if home and is_instance_valid(interior_node):
        heading.text=GeoLang.choose("Fridge","Frigorifero")
        fridge_panel_open=true
        interior_node.set_fridge_open(true)
    _grocery_contents(home)
    for action in residents.world.get("actions",[]):
        var id:=str(action.get("id",""))
        if home and InteriorScene.action_fixture(id)=="fridge" and id!="rebirth-home-drink":
            _add_custody_button(id,str(action.get("label",id)))
        if home and id=="rebirth-home-drink":
            _add_custody_button(id,GeoLang.choose("Drink stored water","Bevi acqua dalle scorte"))
    var close_bag:=Button.new()
    close_bag.text=GeoLang.choose("Close","Chiudi")
    close_bag.pressed.connect(func():
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
    action_list.add_child(close_bag)
    _reset_action_scroll()
    actions_panel.show()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE

func _open_identity() -> void:
    for child in action_list.get_children():
        action_list.remove_child(child)
        child.queue_free()
    var heading:=Label.new()
    heading.text=GeoLang.choose("Identity","Identità")
    action_list.add_child(heading)
    var bag_button:=Button.new()
    bag_button.text=GeoLang.choose("Grocery bag · K","Borsa della spesa · K")
    bag_button.pressed.connect(_open_groceries)
    action_list.add_child(bag_button)
    var inspect:=Button.new()
    inspect.text=GeoLang.choose("Inspect my arms · B","Guarda le mie braccia · B")
    inspect.pressed.connect(func():
        inspecting_body=true
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
    action_list.add_child(inspect)
    var passport=residents.world.get("life",{}).get("passport")
    var info:=Label.new()
    info.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    if passport is Dictionary:
        var birth:="Unknown / Sconosciuta"
        if passport.get("birthYear")!=null:
            birth="World year / Anno %s · day / giorno %s" % [passport.get("birthYear"),passport.get("birthDayOfYear")]
        var age:=int(passport.get("age",-1))
        info.text="Name / Nome: %s\nAge / Età: %s\nBirth / Nascita: %s\nBirthplace / Luogo: %s\nLife / Vita: #%s" % [passport.get("name",""),str(age) if age>=0 else "—",birth,passport.get("birthplace",""),passport.get("incarnation",0)]
        var occupation=passport.get("occupation")
        var residence=passport.get("residence")
        info.text+="\nOccupation / Professione: "+("Unemployed / Disoccupato" if occupation==null else str(occupation))
        info.text+="\nResidence / Residenza: "+("No fixed home / Senza dimora fissa" if residence==null else str(residence))
        if passport.get("alias")!=null:info.text+="\nAlias: "+str(passport.get("alias"))
        if passport.get("parentA")!=null:info.text+="\nParent / Genitore: "+str(passport.get("parentA"))
        if passport.get("parentB")!=null:info.text+="\nParent / Genitore: "+str(passport.get("parentB"))
        info.text+="\n\nPrivate identity / Identità privata"
    else:
        info.text="Awaiting birth. / In attesa della nascita."
    action_list.add_child(info)
    if residents.world.get("actions",[]).any(func(a):return str(a.get("id","")).begins_with("rebirth-conviction-")):
        var beliefs:=Button.new()
        beliefs.text=GeoLang.choose("Personal beliefs","Convinzioni personali")
        beliefs.pressed.connect(_open_beliefs)
        action_list.add_child(beliefs)
    var pockets:=Label.new()
    pockets.text="Pockets / Tasche"
    for item in residents.world.get("pockets",[]):pockets.text+="\n"+str(item.get("name",""))+" ×"+str(item.get("count",0))
    if residents.world.get("pockets",[]).is_empty():pockets.text+="\nEmpty / Vuote"
    pockets.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    action_list.add_child(pockets)
    var tattoo_heading:=Label.new()
    tattoo_heading.text=GeoLang.choose("My body · tattoos (B: inspect arms)","Il mio corpo · tatuaggi (B: guarda le braccia)")
    tattoo_heading.add_theme_font_size_override("font_size",20)
    action_list.add_child(tattoo_heading)
    var marks: Array=residents.world.get("tattoos",[])
    if marks.is_empty():
        var empty:=Label.new()
        empty.text=GeoLang.choose("No tattoos yet","Nessun tatuaggio")
        action_list.add_child(empty)
    for mark in marks:
        var label:=str(mark.get("name",""))
        var source:=GeoLang.choose("Prison","Carcere") if str(mark.get("origin",""))=="PRISON" else GeoLang.choose("Studio","Studio")
        var detail:="%s\n%s · %s\n%s %s/100 · %s %s" % [GeoLang.pair(label),source,GeoLang.pair(str(mark.get("placement",""))),GeoLang.choose("Quality","Qualità"),mark.get("quality",0),GeoLang.choose("Day","Giorno"),mark.get("day",0)]
        _add_tattoo_card(preload("res://scripts/GeoTattooPreview.gd").design_id(label),detail)
    var close:=Button.new()
    close.text=GeoLang.choose("Close","Chiudi")
    close.pressed.connect(func():
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
    action_list.add_child(close)
    _reset_action_scroll()
    actions_panel.show()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE

func _open_beliefs() -> void:
    for child in action_list.get_children():
        action_list.remove_child(child)
        child.queue_free()
    WorkPanel.label(action_list,GeoLang.choose("Personal beliefs (optional)","Convinzioni personali (facoltative)"))
    for action in residents.world.get("actions",[]):
        var id:=str(action.get("id",""))
        if not id.begins_with("rebirth-conviction-"):continue
        var button:=Button.new()
        var belief:=id.trim_prefix("rebirth-conviction-")
        var labels: Dictionary={"CATHOLIC":["Catholic","Cattolico"],"CHRISTIAN":["Other Christian","Altro cristiano"],"MUSLIM":["Muslim","Musulmano"],"JEWISH":["Jewish","Ebreo"],"BUDDHIST":["Buddhist","Buddhista"],"HINDU":["Hindu","Induista"],"OTHER":["Other faith","Altra fede"],"AGNOSTIC":["Agnostic","Agnostico"],"ATHEIST":["Atheist","Ateo"],"reflect":["Quiet reflection","Riflessione"]}
        var words: Array=labels.get(belief,[belief,belief])
        button.text=GeoLang.choose(str(words[0]),str(words[1]))
        button.pressed.connect(_perform_action.bind(id))
        action_list.add_child(button)
    var back:=Button.new()
    back.text=GeoLang.choose("Back","Indietro")
    back.pressed.connect(_open_identity)
    action_list.add_child(back)
    _reset_action_scroll()
    actions_panel.show()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
    _reset_action_scroll()

func _reset_action_scroll() -> void:
    var scroll:=action_list.get_parent() as ScrollContainer
    if scroll!=null:scroll.set_deferred("scroll_vertical",0)

func _open_actions(work_only: bool=false, expanded: bool=false) -> void:
    for child in action_list.get_children():
        action_list.remove_child(child)
        child.queue_free()
    var title:=Label.new()
    title.add_theme_font_size_override("font_size",22)
    title.modulate=Color("#f1d8a2")
    title.text=GeoLang.choose("Office computer","Computer ufficio") if work_only else (GeoLang.choose("Life","Vita") if bool(residents.world.get("rebirth",false)) else GeoLang.choose("Actions","Azioni"))
    action_list.add_child(title)
    var info:=Label.new()
    info.text=GeoLang.choose("Available activities","Attività disponibili")
    action_list.add_child(info)
    if str(residents.world.get("life",{}).get("phase",""))=="CHOICE" and not bool(residents.world.get("confined",false)):
        title.text=GeoLang.choose("Your next life","La tua prossima vita")
        info.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
        var choices: Array=residents.world.get("actions",[])
        var returning:=false
        for action in choices:
            if str(action.get("id",""))=="rebirth-return":returning=true
        info.text=GeoLang.choose("Your previous life ended. Its history and city are preserved. Continue to the next life.","La tua vita precedente è terminata. La storia e la città sono conservate. Continua nella prossima vita.") if returning else GeoLang.choose("No active character yet. Choose an available action below. The same city and save are preserved.","Nessun personaggio attivo. Scegli un'azione disponibile. La città e il salvataggio sono conservati.")
        if choices.any(func(a):return str(a.get("id",""))=="rebirth-first-boy"):
            title.text=GeoLang.choose("Create your character","Crea il tuo personaggio")
            info.text=GeoLang.choose("Choose the sex of your next newborn character.","Scegli il sesso del tuo nuovo personaggio.")
        for action in choices:
            var id:=str(action.get("id",""))
            if not id.begins_with("rebirth-"):continue
            _add_custody_button(id,str(action.get("label",id)))
        if choices.is_empty():
            WorkPanel.label(action_list,GeoLang.choose("Waiting for the server to provide life choices.","In attesa delle scelte di vita dal server."))
        WorkPanel.label(action_list,GeoLang.choose("The game chooses a family or creates a new household if needed.","Il gioco sceglie una famiglia o ne crea una nuova se necessario."))
        # No unrelated actions or false health values.
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if bool(residents.world.get("confined",false)):
        title.text=GeoLang.pair(str(room.get("label","Police custody / Custodia")))
        var justice: Dictionary=residents.world.get("justice",{})
        info.text="%s · %s min %s" % [GeoLang.status(str(justice.get("status",""))),justice.get("minutesRemaining",0),GeoLang.choose("remaining","rimanenti")]
        var note:=Label.new()
        note.text=GeoLang.choose("Outdoor recreation · 09:00–11:00 / 15:00–17:00","Ora d’aria · 09:00–11:00 / 15:00–17:00") if str(justice.get("status",""))=="PRISON" else GeoLang.choose("Food, water, rest and activities","Cibo, acqua, riposo e attività")
        note.text+="\n%02d:%02d · %s" % [int(residents.minute/60),residents.minute%60,GeoLang.yard_hint(str(justice.get("status","")),residents.world.get("actions",[]),residents.minute)]
        note.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
        action_list.add_child(note)
        var custody_actions: Array=residents.world.get("actions",[])
        if residents.action_pending:
            var busy:=Label.new()
            busy.text=GeoLang.choose("An activity is in progress. Please wait for the result.","Attività in corso. Attendi il risultato.")
            busy.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
            action_list.add_child(busy)
        var priority:=["custody-fast-forward","custody-yard-enter","custody-yard-wait","custody-yard-return"]
        for item in custody_actions:
            var id:=str(item.get("id",""))
            if id in priority:
                _add_custody_button(id,str(item.get("label",id)))
        if str(justice.get("status",""))=="PRISON":
            var balance:=int(residents.world.get("money",0))
            var tattoos:=Label.new()
            tattoos.text=GeoLang.choose("Tattoos","Tatuaggi")+" · €5 · "+GeoLang.choose("Cash","Contanti")+": €"+str(balance)
            tattoos.add_theme_font_size_override("font_size",18)
            action_list.add_child(tattoos)
            var available:=false
            for item in custody_actions:
                var id:=str(item.get("id",""))
                if not id.begins_with("local-tattoo-"):continue
                available=true
                _add_tattoo_card(id.trim_prefix("local-tattoo-"),GeoLang.pair(str(item.get("label",id))),id)
            var tattoo_note:=Label.new()
            tattoo_note.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
            tattoo_note.text=GeoLang.choose("Permanent mark · I: view tattoos. Prison tattoos reduce health and hygiene.","Segno permanente · I: vedi tatuaggi. I tatuaggi in carcere riducono salute e igiene.") if available else (GeoLang.choose("You need €5 for a tattoo.","Servono €5 per un tatuaggio.") if balance<5 else GeoLang.choose("No new design available for this character.","Nessun nuovo disegno disponibile per questo personaggio."))
            action_list.add_child(tattoo_note)
        var activities:=Label.new()
        activities.text=GeoLang.choose("Daily activities","Attività quotidiane")
        activities.add_theme_font_size_override("font_size",18)
        action_list.add_child(activities)
        for item in custody_actions:
            var id:=str(item.get("id",""))
            if not id.begins_with("custody-") or id in priority:continue
            _add_custody_button(id,str(item.get("label",id)))
        var close_custody:=Button.new()
        close_custody.text=GeoLang.choose("Close","Chiudi")
        close_custody.pressed.connect(func():
            actions_panel.hide()
            Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
        action_list.add_child(close_custody)
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if str(residents.world.get("life",{}).get("phase",""))=="CHILDHOOD":
        var childhood: Dictionary=residents.world["life"]
        var years:=int(childhood.get("age",0))
        title.text=GeoLang.choose("Childhood","Infanzia")+" · "+str(years)+GeoLang.choose(" years"," anni")
        info.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
        info.text=GeoLang.choose("Childhood progresses automatically while playing.","L'infanzia prosegue automaticamente durante il gioco.")
        if years<6:
            info.text+="\n"+GeoLang.choose("You can skip the early years to begin walking.","Puoi saltare i primi anni per iniziare a camminare.")
        for action in residents.world.get("actions",[]):
            if str(action.get("id",""))=="rebirth-skip-adult":
                var skip:=Button.new()
                skip.text=GeoLang.choose("Skip childhood — become 18","Salta infanzia — compi 18 anni")
                skip.custom_minimum_size.y=48
                skip.pressed.connect(func():
                    var confirm:=ConfirmationDialog.new()
                    confirm.dialog_text=GeoLang.choose("Skip the remaining childhood years?","Saltare gli anni rimanenti dell’infanzia?")
                    add_child(confirm)
                    confirm.confirmed.connect(func():
                        confirm.queue_free()
                        _perform_action("rebirth-skip-adult"))
                    confirm.canceled.connect(confirm.queue_free)
                    confirm.popup_centered())
                action_list.add_child(skip)
                break
        for action in residents.world.get("actions",[]):
            var id:=str(action.get("id",""))
            if id in ["rebirth-prologue-step","rebirth-skip-adult"] or id.begins_with("rebirth-homework-answer-"):continue
            if id.begins_with("rebirth-child-travel-"):continue
            if id in ["rebirth-skip-infancy","rebirth-skip-adult","rebirth-child-birthday","rebirth-school-go","rebirth-school-lesson","rebirth-school-friends","rebirth-park-play"] or id.begins_with("rebirth-early-") or id.begins_with("rebirth-youth-") or id.begins_with("rebirth-teen-") or id.begins_with("rebirth-athletics-") or id.begins_with("rebirth-culture-") or id.begins_with("rebirth-hobby-") or id=="rebirth-wake" or id=="rebirth-allowance" or id=="rebirth-child-home" or id.begins_with("rebirth-child-travel-"):
                _add_custody_button(id,str(action.get("label",id)))
        var school: Dictionary=childhood.get("schoolLife",{})
        if years>=6 and not school.is_empty():
            WorkPanel.label(action_list,GeoLang.choose("School days: ","Giorni di scuola: ")+str(childhood.get("schoolDays",0)))
            if bool(school.get("vacation",false)):WorkPanel.label(action_list,GeoLang.choose("School holidays","Vacanze scolastiche"))
            var teen: Dictionary=childhood.get("teenLife",{})
            if years>=13 and not teen.is_empty():
                WorkPanel.label(action_list,GeoLang.choose("Earned: €","Guadagnati: €")+str(teen.get("earned",0)))
                WorkPanel.label(action_list,GeoLang.choose("Career interest: ","Interesse professionale: ")+GeoLang.pair(str(teen.get("pathLabel",""))))
                if bool(teen.get("active",false)):
                    WorkPanel.label(action_list,GeoLang.choose("Library shift: ","Turno in biblioteca: ")+str(teen.get("progress",0))+"/30 min")
            var youth: Dictionary=childhood.get("youthLife",{})
            if bool(youth.get("member",false)):
                WorkPanel.label(action_list,GeoLang.choose("Coding club sessions: ","Lezioni di programmazione: ")+str(youth.get("sessions",0)))
            if not str(youth.get("guest","")).is_empty():
                WorkPanel.label(action_list,GeoLang.choose("Guest: ","Ospite: ")+str(youth.get("guest","")))
            var studies: Dictionary=school.get("studies",{})
            WorkPanel.label(action_list,GeoLang.choose("Average grade: ","Media voti: ")+("%.1f / 10" % float(studies.get("average",0)) if int(studies.get("completed",0))>0 else "—"))
            if bool(studies.get("canAnswer",false)):
                WorkPanel.label(action_list,GeoLang.choose("Homework","Compiti a casa")+" · "+GeoLang.pair(str(studies.get("subject",""))))
                WorkPanel.label(action_list,GeoLang.pair(str(studies.get("question",""))))
                for option in residents.world.get("actions",[]):
                    var homework_id:=str(option.get("id",""))
                    if homework_id.begins_with("rebirth-homework-answer-"):_add_custody_button(homework_id,str(option.get("label","")))
            elif bool(studies.get("pending",false)):
                WorkPanel.label(action_list,GeoLang.choose("Homework waiting at home","Compiti da fare a casa"))
            for friend in school.get("friends",[]):
                WorkPanel.label(action_list,str(friend.get("name",""))+" · "+GeoLang.choose("Friendship","Amicizia")+" "+str(friend.get("affinity",0))+"%")
        for member in residents.world.get("household",[]):
            var role: String=GeoLang.choose("Parent","Genitore") if str(member.get("relationship",""))=="PARENT" else (GeoLang.choose("Caregiver","Educatore") if str(member.get("relationship",""))=="CAREGIVER" else GeoLang.choose("Household","Familiare"))
            var state: String=str(member.get("status",""))
            var availability: String=GeoLang.choose("Deceased","Deceduto") if state=="DECEASED" else (GeoLang.choose("At home","A casa") if state in ["AT_HOME","SLEEPING"] else GeoLang.choose("Away","Fuori casa"))
            WorkPanel.label(action_list,str(member.get("name",""))+" · "+role+" · "+availability)
        var close_child:=Button.new()
        close_child.text=GeoLang.choose("Continue playing","Continua a giocare")
        close_child.pressed.connect(func():
            actions_panel.hide()
            Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
        action_list.add_child(close_child)
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if str(room.get("id",""))=="HOME" and not expanded and not work_only:
        title.text=GeoLang.choose("My home","Casa mia")
        info.text=GeoLang.choose("Household members","Membri della famiglia")
        var family_life: Dictionary=residents.world.get("life",{})
        if bool(family_life.get("livingWithParents",false)):
            WorkPanel.label(action_list,GeoLang.choose("You live with your parents. Moving out is optional.","Vivi con i tuoi genitori. Trasferirti è una scelta."))
        for notice in family_life.get("parenting",[]):
            var words:=GeoLang.choose(str(notice.get("message","")),str(notice.get("messageIt","")))
            var amount:=int(notice.get("euros",0))
            if amount>0:words+=" · €"+str(amount)
            WorkPanel.label(action_list,str(notice.get("parentName",""))+": "+words)
            var parent_id:=str(notice.get("parentId",""))
            if bool(notice.get("canAccept",false)):_add_custody_button("rebirth-parent:accept:"+parent_id,GeoLang.choose("Accept","Accetta"))
            _add_custody_button("rebirth-parent:decline:"+parent_id,GeoLang.choose("Decline","Rifiuta"))
        for member in residents.world.get("household",[]):
            var state: String=str(member.get("status",""))
            var status: String
            match state:
                "AT_HOME":status=GeoLang.choose("At home","A casa")
                "SLEEPING":status=GeoLang.choose("Sleeping","Dorme")
                "TRAVELING":status=GeoLang.choose("Traveling","In viaggio")
                "WORKING":status=GeoLang.choose("Working","Al lavoro")
                "DECEASED":status=GeoLang.choose("Deceased","Deceduto")
                _:status=GeoLang.choose("Away","Fuori casa")
            if not bool(member.get("sameHome",false)):status+=" · "+GeoLang.choose("Different home","Altra abitazione")
            WorkPanel.label(action_list,str(member.get("name",""))+" · "+status)
        WorkPanel.label(action_list,GeoLang.choose("Walk to an object and press E to use it. This menu is for household information.","Avvicinati a un oggetto e premi E per usarlo. Questo menu mostra le informazioni sulla casa."))
        if residents.world.get("actions",[]).any(func(a):return str(a.get("id",""))=="rebirth-wake"):
            _add_custody_button("rebirth-wake",GeoLang.choose("Wake up","Svegliati"))
        var garage_actions: Array=[]
        for action in residents.world.get("actions",[]):
            if str(action.get("id","")).begins_with("local-garage-"):garage_actions.append(action)
        if not garage_actions.is_empty():
            WorkPanel.label(action_list,GeoLang.choose("Home garage","Garage privato"))
            for action in garage_actions:_add_custody_button(str(action.get("id","")),str(action.get("label","")))
        var more_home:=Button.new()
        more_home.text=GeoLang.choose("Other activities","Altre attività")
        more_home.pressed.connect(func():_open_actions(false,true))
        action_list.add_child(more_home)
        var close_home:=Button.new()
        close_home.text=GeoLang.choose("Close","Chiudi")
        close_home.pressed.connect(func():
            actions_panel.hide()
            Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
        action_list.add_child(close_home)
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if str(room.get("id","")) in ["PIZZERIA","GELATERIA","RESTAURANT","PHARMACY","BARBERSHOP","SUPERMARKET","HOTEL"] and not expanded and not work_only:
        var venue_id:=str(room.get("id",""))
        title.text=GeoLang.pair(str(room.get("label",venue_id)))
        for service in residents.world.get("phone",{}).get("services",[]):
            if str(service.get("location",{}).get("id",""))==venue_id:
                title.text=GeoLang.choose(str(service.get("location",{}).get("label",venue_id)),str(service.get("italian",venue_id)))
                break
        info.text=GeoLang.choose("Available services","Servizi disponibili")
        if venue_id=="SUPERMARKET":_grocery_contents(false)
        var available:=0
        for action in residents.world.get("actions",[]):
            var id:=str(action.get("id",""))
            if id.begins_with("local-venue-") or id.begins_with("local-grocery-buy-"):
                _add_custody_button(id,str(action.get("label","")))
                available+=1
        if available==0:
            WorkPanel.label(action_list,GeoLang.choose("No service available: check staff, opening hours, money or stock.","Nessun servizio disponibile: controlla personale, orario, denaro e scorte."))
        var close_venue:=Button.new()
        close_venue.text=GeoLang.choose("Close","Chiudi")
        close_venue.pressed.connect(func():
            actions_panel.hide()
            Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
        action_list.add_child(close_venue)
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if seated and not terrace_seat.is_empty() and not work_only:
        title.text="Terrazza · Bar Centrale"
        info.text=GeoLang.choose("Order at the table","Ordina al tavolino")
        var available:=0
        for action in residents.world.get("actions",[]):
            var id:=str(action.get("id",""))
            if id.begins_with("local-terrace-"):
                _add_custody_button(id,str(action.get("label",id)))
                available+=1
        if available==0:
            WorkPanel.label(action_list,GeoLang.choose("Service unavailable: check staff, stock and opening hours.","Servizio non disponibile: controlla personale, scorte e orario."))
        var close_terrace:=Button.new()
        close_terrace.text=GeoLang.choose("Close","Chiudi")
        close_terrace.pressed.connect(func():
            actions_panel.hide()
            Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
        action_list.add_child(close_terrace)
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if str(room.get("id",""))=="CAFE" and not expanded and not work_only:
        title.text="Bar Centrale"
        info.text=GeoLang.choose("Open 07:00–21:00 · choose an order","Aperto 07:00–21:00 · scegli cosa ordinare")
        var count:=0
        for action in residents.world.get("actions",[]):
            var id:=str(action.get("id",""))
            if id.begins_with("rebirth-cafe-") or id.begins_with("cafe:"):
                _add_custody_button(id,str(action.get("label","")))
                count+=1
        if count==0:
            WorkPanel.label(action_list,GeoLang.choose("No orders currently available. Check time, cash and needs.","Nessun ordine disponibile. Controlla orario, contanti e bisogni."))
        var more:=Button.new()
        more.text=GeoLang.choose("Other actions","Altre azioni")
        more.pressed.connect(func():_open_actions(false,true))
        action_list.add_child(more)
        _reset_action_scroll()
        actions_panel.show()
        Input.mouse_mode=Input.MOUSE_MODE_VISIBLE
        return
    if bool(residents.world.get("rebirth",false)) and expanded and str(room.get("id",""))!="HOME":
        var life: Dictionary=residents.world.get("life",{})
        var biography:=Label.new()
        biography.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
        biography.text=_life_summary()+"\nSavings / Risparmi: €"+str(life.get("savings",0))
        if life.get("parentA")!=null:biography.text+="\nParents / Genitori: "+str(life.get("parentA"))+" + "+str(life.get("parentB"))
        var conviction=life.get("conviction")
        if conviction is Dictionary:biography.text+="\nBelief / Convinzione: "+str(conviction.get("belief",""))
        var psych=life.get("psychology")
        if psych is Dictionary:biography.text+="\nStress: %s · Loneliness / Solitudine: %s · Satisfaction / Soddisfazione: %s" % [psych.get("stress",0),psych.get("loneliness",0),psych.get("satisfaction",0)]
        var substance=life.get("substance")
        if substance is Dictionary and int(substance.get("dependence",0))>0:biography.text+="\nDependence / Dipendenza: "+str(substance.get("dependence",0))
        var clinical=life.get("clinical")
        if clinical is Dictionary:
            var pending=str(clinical.get("requested",""))
            if not pending.is_empty():biography.text+="\nAppointment / Visita: "+pending
            for condition in clinical.get("diagnosed",[]):biography.text+="\n"+str(condition.get("name",""))+" · "+str(condition.get("status",""))
        var athletics=life.get("athletics")
        if athletics is Dictionary and not str(athletics.get("club","")).is_empty():
            biography.text+="\n"+str(athletics.get("club",""))+" · Skill / Abilità: "+str(athletics.get("skill",0))+" · Wins / Vittorie: "+str(athletics.get("wins",0))
        var culture=life.get("culture")
        if culture is Dictionary and int(culture.get("works",0))>0:
            biography.text+="\nCreative works / Opere: "+str(culture.get("works",0))+" · Sales / Vendite: "+str(culture.get("sales",0))+" · Reputation / Reputazione: "+str(culture.get("reputation",0))
        action_list.add_child(biography)
        var search=life.get("childSearch")
        if search is Dictionary and str(search.get("status","NONE"))!="NONE":
            var warning:=Label.new()
            warning.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
            warning.text="Expected home / Rientro previsto · "+str(search.get("status",""))+" · "+str(search.get("minutesOverdue",0))+" min"
            if search.get("searchingParent")!=null:warning.text+="\nSearching / Ti cerca: "+str(search.get("searchingParent"))
            action_list.add_child(warning)
        var upbringing=life.get("upbringing")
        if upbringing is Dictionary and int(upbringing.get("observedDays",0))>0:
            var development:=Label.new()
            development.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
            development.text="Childhood / Infanzia\nSecurity / Sicurezza: %s · Confidence / Fiducia: %s · Independence / Autonomia: %s\nDays together / Giorni insieme: %s/%s" % [upbringing.get("security",50),upbringing.get("confidence",50),upbringing.get("independence",50),upbringing.get("supportedDays",0),upbringing.get("observedDays",0)]
            action_list.add_child(development)
        var relatives: Array=life.get("familyTree",[])
        if not relatives.is_empty():
            var tree:=Label.new()
            tree.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
            tree.text="Family tree / Albero genealogico"
            for relative in relatives:
                tree.text+="\n%s / %s: %s · %s%s" % [relative.get("role",""),relative.get("roleIt",""),relative.get("name",""),relative.get("age",0),"" if relative.get("alive",true) else " · Deceased / Deceduto"]
                if int(relative.get("incarnation",0))>0:tree.text+=" · Life / Vita #"+str(relative.get("incarnation"))
            action_list.add_child(tree)
    var work: Dictionary=residents.world.get("work",{})
    if work_only or str(room.get("id",""))=="SCHOOL":WorkPanel.build(action_list,work,_perform_action)
    elif work.get("workspace") is Dictionary:
        var hint:=Label.new()
        hint.text="Use E at an office computer / Usa il PC in ufficio"
        hint.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
        action_list.add_child(hint)
    if str(room.get("id","")) in ["OFFICE","STAZIONE"]:
        var rail: Dictionary=residents.world.get("regionalRail",{})
        if not rail.is_empty():
            WorkPanel.label(action_list,"Rail / Ferrovia · €%s" % rail.get("cash",0))
            for line in rail.get("services",[]):
                WorkPanel.label(action_list,"%s · %s min · €%s\nPassengers / Passeggeri: %s/%s · Cargo / Merci: %s %s · Trips / Corse: %s" % [line.get("destination",""),line.get("tripMinutes",0),line.get("fare",0),line.get("passengers",0),line.get("seats",16),line.get("cargo",0),line.get("cargoItem",""),line.get("trips",0)])
    if str(room.get("id",""))=="OFFICE":
        var bus_fleet: Dictionary=residents.world.get("municipalBusFleet",{})
        if not bus_fleet.is_empty():
            WorkPanel.label(action_list,"Bus fleet / Autolinee · €%s" % bus_fleet.get("cash",0))
            for bus in bus_fleet.get("buses",[]):
                WorkPanel.label(action_list,"Bus %s · %s → %s · %s%%\nPassengers / Passeggeri: %s/%s · Trips / Corse: %s" % [bus.get("id",0),bus.get("from",""),bus.get("to",""),bus.get("condition",100),bus.get("passengers",0),bus.get("seats",12),bus.get("trips",0)])
        for transport in residents.world.get("transportProjects",[]):
            WorkPanel.label(action_list,"%s · Road / Strada %s%% · Bus %s/2\nDemand / Domanda: %s · Repairs / Riparazioni: %s · €%s" % [transport.get("district",""),transport.get("condition",100),transport.get("stage",0),transport.get("demand",0),transport.get("repairs",0),transport.get("spent",0)])
        for infra in residents.world.get("infrastructureProjects",[]):
            WorkPanel.label(action_list,"%s · %s/3 · €%s/%s\nPressure / Pressione: %s days" % [infra.get("id",""),infra.get("stage",0),infra.get("spent",0),infra.get("totalCost",0),infra.get("pressureDays",0)])
        for plant in residents.world.get("industrialProjects",[]):
            WorkPanel.label(action_list,"%s · %s · %s/3\nShortage days / Giorni di carenza: %s · Stock / Scorte: %s · Sold / Venduti: %s" % [plant.get("id",""),plant.get("owner",""),plant.get("stage",0),plant.get("shortageDays",0),plant.get("stock",0),plant.get("sold",0)])
        for home_plot in residents.world.get("residentialPlots",[]):
            WorkPanel.label(action_list,"%s · Owner / Proprietario: %s · %s/3\nUtilities / Utenze: %s · Residents / Abitanti: %s" % [home_plot.get("id",""),home_plot.get("owner",""),home_plot.get("stage",0),"OK" if home_plot.get("connected",false) else "Pending / In attesa",home_plot.get("residents",0)])
        for plot in residents.world.get("commercialPlots",[]):
            WorkPanel.label(action_list,"%s · Owner / Proprietario: %s\nConstruction / Costruzione %s/%s · Weekly rent / Affitto €%s\nTenant / Inquilino: %s · Until / Fino al giorno %s" % [plot.get("id",""),plot.get("owner",""),plot.get("stage",0),plot.get("stages",3),plot.get("weeklyRent",0),plot.get("tenant",""),plot.get("leaseUntil",0)])
        for entry in residents.world.get("businessOwnership",[]):
            if not str(entry.get("npcOwner","")).is_empty():
                WorkPanel.label(action_list,"%s · Owner / Proprietario: %s" % [entry.get("account",""),entry.get("npcOwner","")])
    if work_only:
        for firm in residents.world.get("businessOwnership",[]):
            if not bool(firm.get("owned",false)):continue
            var management: Dictionary=firm.get("management",{})
            var gov: Dictionary=management.get("governance",{})
            WorkPanel.label(action_list,"%s · Cash / Cassa €%s\nDirector / Direttore: %s · Staff / Organico %s/%s · €%s/h" % [firm.get("account",""),firm.get("cash",0),management.get("director",""),management.get("employees",0),management.get("target",0),management.get("hourlyWage",0)])
            WorkPanel.label(action_list,"Department head / Caporeparto: %s\nAccountant / Contabile: %s\nHR / Risorse umane: %s" % [gov.get("departmentHead",""),gov.get("accountant",""),gov.get("hr","")])
            var decisions: Dictionary={"FREEZE_HIRING":"Freeze hiring / Blocco assunzioni","RECRUIT":"Recruit / Assumere","MAINTAIN":"Maintain staff / Mantieni organico","PENDING":"Pending / In attesa"}
            WorkPanel.label(action_list,"Decision / Decisione: %s · Day / Giorno %s" % [decisions.get(gov.get("decision","PENDING"),""),gov.get("decisionDay",0)])
            if int(gov.get("auditDay",0))>0:
                WorkPanel.label(action_list,"Audit / Controllo · Day / Giorno %s · Cash / Cassa €%s · Arrears / Arretrati €%s" % [gov.get("auditDay",0),gov.get("auditCash",0),gov.get("auditArrears",0)])
            var outcomes: Dictionary={"SCHEDULED":"Scheduled / Programmato","HIRED":"Hired / Assunto","REJECTED":"Not hired / Non assunto","NONE":"None / Nessuno"}
            WorkPanel.label(action_list,"Interview / Colloquio: %s · %s · Day / Giorno %s" % [gov.get("candidate",""),outcomes.get(gov.get("interviewResult","NONE"),""),maxi(int(gov.get("appointmentDay",0)),int(gov.get("interviewDay",0)))])
            var order_states: Dictionary={"ORDERED":"Ordered / Ordinato","PAID":"Paid / Pagato","NO_FUNDS":"No funds / Fondi insufficienti","UNFULFILLED":"Unfulfilled / Inevaso","ON_CREDIT":"On credit / A credito"}
            for order in management.get("procurement",[]):
                WorkPanel.label(action_list,"Purchase / Acquisto: %s ×%s · €%s · %s\nSupplier / Fornitore: %s · Day / Giorno %s" % [order.get("item",""),order.get("quantity",0),order.get("amount",0),order_states.get(order.get("status",""),""),order.get("supplier",""),order.get("day",0)])
                if int(order.get("invoiceDay",0))>0:
                    WorkPanel.label(action_list,"Paid invoice / Fattura pagata · Day / Giorno %s · %s units · €%s" % [order.get("invoiceDay",0),order.get("invoiceQuantity",0),order.get("invoiceAmount",0)])
            var trade: Dictionary=management.get("tradeCredit",{})
            WorkPanel.label(action_list,"Supplier debts / Debiti fornitori €%s · Receivables / Crediti €%s" % [trade.get("payables",0),trade.get("receivables",0)])
            for invoice in trade.get("invoices",[]):
                var status_text: String="Paid / Pagata" if int(invoice.get("balance",0))==0 else ("Overdue / Scaduta" if residents.day>int(invoice.get("dueDay",0)) else "Open / Aperta")
                WorkPanel.label(action_list,"%s → %s · %s · €%s\nDue / Scadenza day %s · Balance / Residuo €%s · %s" % [invoice.get("buyer",""),invoice.get("supplier",""),invoice.get("item",""),invoice.get("amount",0),invoice.get("dueDay",0),invoice.get("balance",0),status_text])
            for report in gov.get("reports",[]):
                WorkPanel.label(action_list,"Day / Giorno %s · 06:30–06:30\nCash / Cassa €%s → €%s · Net cash / Flusso netto €%s\nPayroll / Stipendi €%s · Arrears / Arretrati €%s · Bank debt / Debito bancario €%s" % [report.get("day",0),report.get("openingCash",0),report.get("closingCash",0),report.get("netCashChange",0),report.get("payrollPaid",0),report.get("wageDebt",0),report.get("bankDebt",0)])
    var enterprise=residents.world.get("enterprise")
    if enterprise is Dictionary and bool(enterprise.get("yours",false)):
        var summary:=Label.new()
        summary.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
        summary.text="Workshop / Officina\nCompany cash: €%s · machine: %s/100\nParts: %s · staff: %s\nPaid hours today: %s" % [enterprise.get("cash",0),enterprise.get("machineCondition",0),enterprise.get("spareParts",0),enterprise.get("employeeName","—"),enterprise.get("paidHoursToday",0)]
        action_list.add_child(summary)
    if not work_only and expanded:
        PropertyPanel.build(action_list,residents.world.get("property",{}))
        var commerce: Dictionary=residents.world.get("commerce",{})
        var stall=commerce.get("stall")
        if stall is Dictionary and bool(stall.get("registered",false)):
            WorkPanel.label(action_list,"MARKET STALL / BANCARELLA\nStock %s/%s · sales %s · revenue €%s\nPayroll €%s · regular customers %s" % [stall.get("stocked",0),stall.get("capacity",0),stall.get("sales",0),stall.get("revenue",0),stall.get("reserve",0),stall.get("regularCustomers",0)])
            var supply: Dictionary=stall.get("supply",{})
            WorkPanel.label(action_list,"Farm supply €%s · in transit %s · delivered %s" % [supply.get("reserve",0),supply.get("cargo",0),supply.get("delivered",0)])
            for item in stall.get("items",[]):
                WorkPanel.label(action_list,"%s: %s units · €%s" % [item.get("id",""),item.get("stock",0),item.get("price",0)])
        var freight=commerce.get("freight")
        if freight is Dictionary:
            WorkPanel.label(action_list,"FREIGHT / TRASPORTO\n%s · %s %s + %s %s\nTruck: %s · next: %s" % [freight.get("cargoLabel",""),freight.get("firstUnits",0),freight.get("firstLabel",""),freight.get("secondUnits",0),freight.get("secondLabel",""),freight.get("truckPlace",""),str(freight.get("nextDestination","Unload"))])
        var logistics=commerce.get("logistics")
        if logistics is Dictionary and bool(logistics.get("yours",false)):
            var accounts: Dictionary=logistics.get("financials",{})
            WorkPanel.label(action_list,"CARRIER / TRASPORTI\nCash €%s · truck condition %s/100 · operating net €%s\nDriver: %s" % [logistics.get("cash",0),logistics.get("condition",0),accounts.get("operatingNet",0),str(logistics.get("driverName",""))])
            var second: Dictionary=logistics.get("secondTruck",{})
            if bool(second.get("purchased",false)):WorkPanel.label(action_list,"Truck 2 · condition %s/100 · driver %s · deliveries %s" % [second.get("condition",0),str(second.get("driverName","")),second.get("completed",0)])
    if not work_only and not expanded and str(residents.world.get("life",{}).get("phase",""))!="CHOICE":
        var more:=Button.new()
        more.text=GeoLang.choose("More life actions","Altre azioni")
        more.pressed.connect(_open_actions.bind(false,true))
        action_list.add_child(more)
    for action in residents.world.get("actions",[]):
        var id:=str(action.get("id",""))
        if work_only and not id.begins_with("firm:"):continue
        if id.begins_with("rebirth-travel-") or id.begins_with("rebirth-conviction-") or id.begins_with("rebirth-chat-"):continue
        if id.begins_with("rebirth-job-") and str(room.get("id","")) not in ["OFFICE","MARKET","CAFE","BAKERY","PIZZERIA","GELATERIA"]:continue
        if id in ["rebirth-home-go","rebirth-home-exit"]:continue
        if id.begins_with("firm:") and not work_only:continue
        if not work_only and not expanded and str(residents.world.get("life",{}).get("phase",""))=="LINKED_ADULT" and (id.begins_with("rebirth-travel-") or id.begins_with("rebirth-job-") or id.begins_with("rebirth-conviction-") or id.begins_with("rebirth-culture-") or id.begins_with("rebirth-athletics-") or id.begins_with("rebirth-chat-")):continue
        if str(room.get("id",""))=="HOME" and not InteriorScene.action_fixture(id).is_empty():continue
        if id.begins_with("local-tattoo-"):
            _add_tattoo_card(id.trim_prefix("local-tattoo-"),GeoLang.pair(str(action.get("label",""))),id)
            continue
        var button:=Button.new()
        button.text=GeoLang.pair(str(action.get("label","")))
        button.pressed.connect(_perform_action.bind(str(action.get("id",""))))
        action_list.add_child(button)
    var close:=Button.new()
    close.text=GeoLang.choose("Close","Chiudi")
    close.pressed.connect(func():
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
    action_list.add_child(close)
    _reset_action_scroll()
    actions_panel.show()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE

func _add_tattoo_card(design: String,description: String,purchase_id: String="") -> void:
    var row:=HBoxContainer.new()
    row.add_theme_constant_override("separation",12)
    action_list.add_child(row)
    var preview=preload("res://scripts/GeoTattooPreview.gd").new()
    preview.configure(design)
    row.add_child(preview)
    var details:=VBoxContainer.new()
    details.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    row.add_child(details)
    var text_label:=Label.new()
    text_label.text=description
    text_label.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    details.add_child(text_label)
    if not purchase_id.is_empty():
        var buy:=Button.new()
        buy.text=GeoLang.choose("Get this tattoo","Fai questo tatuaggio")
        buy.pressed.connect(func():
            var confirm:=ConfirmationDialog.new()
            confirm.title=GeoLang.choose("Permanent tattoo","Tatuaggio permanente")
            confirm.dialog_text=description+"\n"+GeoLang.choose("Confirm permanent forearm tattoo?","Confermi il tatuaggio permanente sull’avambraccio?")
            add_child(confirm)
            confirm.confirmed.connect(func():
                _perform_action(purchase_id)
                confirm.queue_free())
            confirm.canceled.connect(confirm.queue_free)
            confirm.popup_centered())
        details.add_child(buy)

func _add_custody_button(id: String,label: String) -> void:
    var button:=Button.new()
    button.text=GeoLang.custody_action(id,label)
    var command:=id
    if id=="custody-fast-forward" and residents.custody_fast_forward:
        button.text=GeoLang.choose("Stop fast-forward","Interrompi avanzamento rapido")
        command="custody-fast-forward-stop"
    button.custom_minimum_size.y=36
    button.pressed.connect(_perform_action.bind(command))
    action_list.add_child(button)

func _home_fixture_label(id: String) -> String:
    match id:
        "tap":return GeoLang.choose("Drink tap water","Bevi dal rubinetto")
        "meal":return GeoLang.choose("Use stove","Usa i fornelli")
        "wash":return GeoLang.choose("Wash at the sink","Lavati al lavandino")
        "clean":return GeoLang.choose("Clean home","Pulisci casa")
        "fridge":return GeoLang.choose("Open fridge","Apri frigorifero")
        "rest":return GeoLang.choose("Rest on bed","Riposa sul letto")
        "light":return GeoLang.choose("Switch lights","Accendi o spegni la luce")
        "seat":return GeoLang.choose("Sit on sofa","Siediti sul divano")
        "chair":return GeoLang.choose("Sit on chair","Siediti sulla sedia")
        "tv":return GeoLang.choose("Watch TV","Guarda la TV")
        "shower":return GeoLang.choose("Take a shower","Fai la doccia")
        "toilet":return GeoLang.choose("Use toilet","Usa il WC")
        "laundry":return GeoLang.choose("Washing machine","Lavatrice")
    return id

func _near_terrace_seat(pos: Vector2) -> Dictionary:
    if seated or driving or not room.is_empty() or not residents.connected or residents.action_pending or pedestrian_fall>0.0 or not walker.is_on_floor():return {}
    if not CafeSeats.allowed(residents.world,residents.minute):return {}
    return CafeSeats.nearest(city.get("ducale_tables",[]),pos,residents.world.get("residents",[]))

func _sit_on_terrace(seat: Dictionary) -> void:
    if seated:return
    saved_head_position=head.position
    var chair: Vector2=seat["chair"]
    var eye:=terrain.point_at(chair,1.22)
    seat_camera_offset=eye-walker.position
    terrace_seat=seat
    seated=true
    walker.velocity=Vector3.ZERO
    walker.rotation.y=float(seat["heading"])
    head.position=walker.basis.inverse()*seat_camera_offset
    residents.last_message=GeoLang.choose("Seated at the terrace · E or Space to stand","Seduto al tavolino · E o Spazio per alzarti")
    _update_navigation()

func _sit_at_fixture(id: String) -> void:
    if seated:return
    saved_head_position=head.position
    var local: Vector2=Vector2(-5.35,5.45) if id=="seat" else Vector2(-1.55,4.45)
    var eye:=Vector3(room_exit.x+local.x,151.20,room_exit.y+local.y)
    seat_camera_offset=eye-walker.position
    seated=true
    walker.velocity=Vector3.ZERO
    head.position=walker.basis.inverse()*seat_camera_offset
    residents.last_message=GeoLang.choose("E or Space: stand up","E o Spazio: alzati")
    _update_navigation()

func _stand_from_seat() -> void:
    if not seated:return
    seated=false
    terrace_seat.clear()
    head.position=saved_head_position
    _update_navigation()

func _use_home_fixture(id: String,pos: Vector2) -> void:
    if id=="light" and is_instance_valid(interior_node):
        interior_node.toggle_home_lights()
        residents.last_message=GeoLang.choose("Lights on","Luci accese") if interior_node.lights_on else GeoLang.choose("Lights off","Luci spente")
        _update_navigation()
        return
    if id in ["seat","chair"]:
        _sit_at_fixture(id)
        return
    if residents.action_pending:return
    if id=="fridge":
        _open_groceries()
        return
    var actions: Array=residents.world.get("actions",[])
    var action_id: String="rebirth-home-"+id
    if id in ["meal","laundry"]:
        _open_fixture_actions(id)
        return
    if actions.any(func(a):return str(a.get("id",""))==action_id):
        residents.perform(action_id,pos)
    else:
        residents.last_message=GeoLang.choose("Activity unavailable: check your needs, supplies or utilities.","Attività non disponibile: controlla necessità, scorte o servizi.")
    _update_navigation()

func _open_fixture_actions(fixture: String) -> void:
    for child in action_list.get_children():
        action_list.remove_child(child)
        child.queue_free()
    var heading:=Label.new()
    heading.text=_home_fixture_label(fixture)
    action_list.add_child(heading)
    var count: int=0
    for action in residents.world.get("actions",[]):
        var id: String=str(action.get("id",""))
        if InteriorScene.action_fixture(id)!=fixture:continue
        if fixture=="meal" and id=="rebirth-home-meal":
            _add_custody_button(id,GeoLang.choose("Prepare a meal","Prepara un pasto"))
        elif fixture=="laundry" and id=="rebirth-home-buy-washer":
            _add_custody_button(id,GeoLang.choose("Buy washing machine (€60)","Compra lavatrice (€60)"))
        elif fixture=="laundry" and id=="rebirth-home-laundry":
            _add_custody_button(id,GeoLang.choose("Wash clothes","Lava i vestiti"))
        else:_add_custody_button(id,str(action.get("label",id)))
        count+=1
    if count==0:WorkPanel.label(action_list,GeoLang.choose("Nothing available: check supplies and needs.","Nessuna azione disponibile: controlla scorte e necessità."))
    var close:=Button.new()
    close.text=GeoLang.choose("Close","Chiudi")
    close.pressed.connect(func():
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED)
    action_list.add_child(close)
    _reset_action_scroll()
    actions_panel.show()
    Input.mouse_mode=Input.MOUSE_MODE_VISIBLE

func _home_action_completed(id: String) -> void:
    if str(room.get("id",""))=="HOME" and is_instance_valid(interior_node):
        interior_node.animate_home_action(id)
        if id=="rest":rest_visual_timer=2.5
        if is_instance_valid(home_hands):home_hands.play_action(id)

func _perform_action(id: String) -> void:
    var pos:=Vector2(walker.position.x,walker.position.z)
    var fixture: String=InteriorScene.action_fixture(id)
    if str(room.get("id",""))=="HOME" and not fixture.is_empty() and InteriorScene.home_fixture(pos-room_exit)!=fixture:
        residents.last_message=GeoLang.choose("Approach the correct object first.","Avvicinati prima all’oggetto giusto.")
        return
    if residents.perform(id,pos):
        actions_panel.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
    _update_navigation()

func _change_interior(next_room: Dictionary) -> void:
    if seated:_stand_from_seat()
    rest_visual_timer=0.0
    if is_instance_valid(rest_overlay):rest_overlay.color=Color(0,0,0,0)
    if is_instance_valid(town_audio):town_audio.play_effect("door")
    audio_timer=0.0
    if is_instance_valid(interior_node):
        remove_child(interior_node)
        interior_node.queue_free()
        interior_node=null
    fridge_panel_open=false
    if is_instance_valid(home_hands):home_hands.cancel()
    var was_inside:=not room.is_empty()
    var was_confined:=str(room.get("id","")) in ["CUSTODY","PRISON_CELL","PRISON_YARD"]
    room=next_room
    walker.velocity=Vector3.ZERO
    if not room.is_empty():
        safe_spawn_pending=false
        room_exit=Vector2(float(room["x"]),float(room["z"]))
        interior_node=InteriorScene.new()
        add_child(interior_node)
        var decor: Dictionary=room.duplicate()
        decor["childhood"]=str(residents.world.get("life",{}).get("phase",""))=="CHILDHOOD"
        decor["familyScene"]=residents.world.get("life",{}).get("familyScene",{})
        interior_node.build(decor)
        walker.position=Vector3(room_exit.x,151.05,room_exit.y+(0.0 if str(room.get("id","")) in ["CUSTODY","PRISON_CELL","PRISON_YARD"] else 5.6))
        walker.rotation.y=0
        head.rotation.x=0
        for key in pending_chunks.keys():_cancel_pending_chunk(key)
        for node in chunks.values():node.hide()
        district_sign.hide()
        owned_car.hide()
        civilian_car.hide()
        reserve_bus.hide()
        if is_instance_valid(reserve_truck):reserve_truck.hide()
        if is_instance_valid(reserve_scooter):reserve_scooter.hide()
        if is_instance_valid(reserve_motorcycle):reserve_motorcycle.hide()
        if is_instance_valid(own_scooter):own_scooter.hide()
        if is_instance_valid(own_motorcycle):own_motorcycle.hide()
        parked_bike.hide()
        _sync_patrols([])
        _sync_commutes([])
        city_map.hide()
        minimap.hide()
    else:
        for node in chunks.values():node.show()
        var place: Dictionary=residents.world.get("playerDistrict",{})
        if not place.is_empty():room_exit=Vector2(float(place["x"]),float(place["z"]))
        _schedule_street_spawn(room_exit)
        leaving_building=was_inside and not was_confined
        actions_panel.hide()
        city_map.hide()
        chat.hide()
        Input.mouse_mode=Input.MOUSE_MODE_CAPTURED
    _update_navigation()

func _sync_spawn(point: Vector2) -> void:
    if not room.is_empty():return
    _schedule_street_spawn(point)
    _update_navigation()

func _schedule_street_spawn(point: Vector2) -> void:
    safe_spawn_origin=point
    leaving_building=false
    safe_spawn_pending=true
    walker.position=terrain.point_at(point,1.05)
    walker.velocity=Vector3.ZERO
    _stream()

# Run after streamed collision bodies enter the physics world.
func _resolve_street_spawn() -> void:
    if not room.is_empty():return
    var capsule:=CapsuleShape3D.new()
    capsule.radius=0.34
    capsule.height=1.8
    var query:=PhysicsShapeQueryParameters3D.new()
    query.shape=capsule
    query.exclude=[walker.get_rid()]
    query.collision_mask=walker.collision_mask
    var vehicles: Array[Vector2]=[]
    for key in ["civilianCar","parkedCar","parkedBus","parkedTruck","parkedScooter","parkedMotorcycle","ownedScooter","ownedMotorcycle"]:
        var record=residents.world.get(key)
        if record is Dictionary:
            var parked:=Vector2(float(record["x"]),float(record["z"]))
            if key=="parkedCar":parked.x+=2.5
            vehicles.append(parked)
    var doors: Array[Dictionary]=[]
    if leaving_building:
        var buildings: Array=[]
        for key in chunks:
            buildings.append_array(city["chunks"][key].get("buildings",[]))
        doors=DoorPlacement.candidates(buildings,safe_spawn_origin)
        var district: Dictionary=residents.world.get("playerDistrict",{})
        if exterior_doors.has(str(district.get("id",""))):
            doors.clear()
            doors.append(exterior_doors[str(district["id"])])
        if str(district.get("id",""))==str(city_map.home_location.get("id","")) and not home_door.is_empty():
            doors.clear()
            doors.append(home_door)
        for door in doors:
            var spawn: Vector2=door["spawn"]
            if not DoorPlacement.clear_of_vehicles(spawn,vehicles):continue
            var at: Vector3=terrain.point_at(spawn,1.05)
            query.transform=Transform3D(Basis.IDENTITY,at)
            if not get_world_3d().direct_space_state.intersect_shape(query,1).is_empty():continue
            walker.position=at
            var normal: Vector2=door["normal"]
            walker.rotation.y=atan2(-normal.x,-normal.y)
            head.rotation=Vector3.ZERO
            walker.velocity=Vector3.ZERO
            if not district.is_empty():exterior_doors[str(district["id"])]=door
            leaving_building=false
            residents.last_message="Outside building / Fuori dall’edificio"
            _stream()
            _update_navigation()
            return
    var candidates: Array[Vector2]=DoorPlacement.fallback_candidates(safe_spawn_origin,leaving_building)
    var road_id:=roads.nearest(safe_spawn_origin)
    if road_id>=0:candidates.append(roads.coordinates[road_id])
    for candidate in candidates:
        if not DoorPlacement.clear_of_vehicles(candidate,vehicles):continue
        var at: Vector3=terrain.point_at(candidate,1.05)
        query.transform=Transform3D(Basis.IDENTITY,at)
        if get_world_3d().direct_space_state.intersect_shape(query,1).is_empty():
            walker.position=at
            walker.velocity=Vector3.ZERO
            if leaving_building:
                residents.last_message="Outside · entrance not mapped / Esterno · ingresso non mappato"
                leaving_building=false
            _stream()
            return
    leaving_building=false
    hud.text+="\nNo clear exit nearby / Nessuna uscita libera"

func _close_dialogue() -> void:
    chat.hide()
    residents.end_conversation()
    Input.mouse_mode=Input.MOUSE_MODE_CAPTURED

func _dialogue_reply(message: String, ok: bool, ended: bool) -> void:
    if not chat.visible:return
    chat.reply(message,ok,residents.dialogue_speaker,residents.dialogue_speech)
    if ended:chat.finish("Conversation ended / Conversazione terminata · Esc")
    elif not ok and residents.conversation_id.is_empty():chat.finish("Esc: close / Chiudi")

func _send_chat(message: String) -> void:
    if message.strip_edges().is_empty() or residents.action_pending:return
    chat.add_line(GeoLang.choose("You: ","Tu: ")+message)
    chat.input.clear()
    chat.set_waiting(true)
    residents.speak(chat_target,message,Vector2(walker.position.x,walker.position.z))

func _weather_sheltered() -> bool:
    # Character origin is above the floor; B1 is 3.2 metres below street level.
    return not room.is_empty() or walker.position.y<-.3

func _update_daylight() -> void:
    if not is_instance_valid(daylight) or sky_environment==null:return
    var hour:=float(residents.minute)/60.0 if residents.connected else 12.0
    var sun_amount:=clampf(sin((hour-6.0)*PI/12.0),0.0,1.0)
    var weather: Dictionary=residents.world.get("weather",{})
    var weather_kind:=str(weather.get("sky","CLEAR"))
    var overcast:=weather_kind!="CLEAR"
    var wet:=weather_kind=="RAIN"
    var now:=Time.get_ticks_msec()
    var elapsed:=0.0 if weather_visual_msec==0 else clampf(float(now-weather_visual_msec)/1000.0,0.0,2.0)
    var target_cloud: float=.18 if weather_kind=="CLEAR" else (.94 if wet else (.86 if weather_kind=="SNOW" else .70))
    var target_fog: float=.0012 if weather_kind=="CLEAR" else (.009 if wet else (.012 if weather_kind=="SNOW" else .004))
    if weather_kind=="FOG":target_fog=.023
    if weather_visual_msec==0:
        road_wetness=1.0 if wet else 0.0
        cloud_cover=target_cloud
        fog_strength=target_fog
    cloud_cover=move_toward(cloud_cover,target_cloud,elapsed*.05)
    fog_strength=move_toward(fog_strength,target_fog,elapsed*.0009)
    weather_visual_msec=now
    road_wetness=move_toward(road_wetness,1.0 if wet else 0.0,elapsed*(.085 if wet else .025))
    (road_material as ShaderMaterial).set_shader_parameter("wetness",road_wetness)
    (road_material as ShaderMaterial).set_shader_parameter("rainfall",1.0 if wet else 0.0)
    daylight.rotation_degrees=Vector3(-12.0-sun_amount*55.0,-35.0+(hour-12.0)*7.0,0)
    daylight.light_energy=(0.045+sun_amount*1.03)*lerpf(1.0,.48,clampf((cloud_cover-.18)/.76,0.0,1.0))
    daylight.light_color=Color("#d0def5").lerp(Color("#ffc68e"),smoothstep(0.0,.22,sun_amount)).lerp(Color("#fff4e3"),smoothstep(.20,.85,sun_amount))
    sky_environment.background_color=Color("#263447").lerp(Color("#9da8b0") if overcast else Color("#a7c7de"),sun_amount)
    var daylight_blend:=smoothstep(0.0,0.40,sun_amount)
    var horizon:=Color("#edc49a").lerp(Color("#d3e3ef"),smoothstep(0.0,0.75,sun_amount))
    horizon=horizon.lerp(Color("#b4c1ca"),clampf((cloud_cover-.18)/.76,0.0,1.0))
    var sky_top:=Color("#101b31").lerp(Color("#5284bd").lerp(Color("#788995"),cloud_cover),daylight_blend)
    var sky_horizon:=Color("#263447").lerp(horizon,daylight_blend)
    sky_material.set_shader_parameter("top_color",sky_top)
    sky_material.set_shader_parameter("horizon_color",sky_horizon)
    sky_material.set_shader_parameter("ground_color",Color("#32372e").lerp(Color("#858973"),daylight_blend))
    sky_material.set_shader_parameter("cloud_cover",cloud_cover)
    sky_material.set_shader_parameter("daylight_amount",daylight_blend)
    sky_material.set_shader_parameter("cloud_shift",hour*.12)
    sky_material.set_shader_parameter("sun_visibility",smoothstep(.0,.08,sun_amount)*(1.0-cloud_cover*.80))
    sky_environment.fog_enabled=not _weather_sheltered()
    sky_environment.fog_density=fog_strength
    sky_environment.fog_light_color=sky_horizon
    mountain_horizon.update_view(walker.position,sun_amount,overcast,sky_horizon,not room.is_empty())
    automatic_lights=sun_amount<=0.25 or wet
    for beam in headlamps:beam.visible=headlight_mode==1 or (headlight_mode==0 and automatic_lights)
    sky_environment.ambient_light_color=Color("#a1b1ce").lerp(Color.WHITE,sun_amount)
    sky_environment.ambient_light_energy=0.29+sun_amount*0.34
    if str(room.get("id",""))=="PRISON_YARD":
        daylight.light_energy*=0.64
        sky_environment.ambient_light_energy*=0.65
    if detail_materials.has("lamp"):
        var lamp: StandardMaterial3D=detail_materials["lamp"]
        lamp.emission_energy_multiplier=0.10 if sun_amount>0.20 else 2.0
    if detail_materials.has("shop_glass"):
        var shop_glass: StandardMaterial3D=detail_materials["shop_glass"]
        shop_glass.emission_energy_multiplier=0.42 if sun_amount<0.20 else 0.08
    if detail_materials.has("glass_warm"):
        var warm: StandardMaterial3D=detail_materials["glass_warm"]
        warm.emission_energy_multiplier=1.1*(1.0-smoothstep(.03,.25,sun_amount))
    var lamp_strength:=1.0-smoothstep(.12,.33,sun_amount)
    for lamp in lamp_pool:lamp.light_energy=1.65*lamp_strength
    _local_lights(lamp_strength>.01 and room.is_empty())
    var season:=str(weather.get("season","SPRING"))
    var foliage:=Color("#657e4c")
    match season:
        "SUMMER":foliage=Color("#4e713e")
        "AUTUMN":foliage=Color("#b08542")
        "WINTER":foliage=Color("#77796a")
    if detail_materials.has("leaves"):detail_materials["leaves"].albedo_color=foliage
    if detail_materials.has("leaves_light"):detail_materials["leaves_light"].albedo_color=foliage.lightened(0.15)

func _local_lights(enabled: bool) -> void:
    var nearby: Array[Vector3]=[]
    if enabled:
        for chunk in chunks.values():
            for at in chunk.get_meta("lamp_positions",[]):
                if walker.position.distance_squared_to(at)<3600:nearby.append(at)
        nearby.sort_custom(func(a: Vector3,b: Vector3):return walker.position.distance_squared_to(a)<walker.position.distance_squared_to(b))
    for i in range(lamp_pool.size()):
        var light: OmniLight3D=lamp_pool[i]
        light.visible=i<nearby.size()
        if light.visible:light.position=nearby[i]

func _point(value: Array,y: float) -> Vector3:
    return Vector3(float(value[0]),y,float(value[1]))

func _quad(out: PackedVector3Array,a: Vector3,b: Vector3,c: Vector3,d: Vector3) -> void:
    out.append_array(PackedVector3Array([a,b,c,a,c,d]))

func _strip(out: PackedVector3Array,record: Dictionary,y: float) -> void:
    var a := _point(record["a"],y)
    var b := _point(record["b"],y)
    var v := (b-a).normalized()
    var side := Vector3(-v.z,0,v.x)*float(record["width"])*0.5
    _quad(out,a+side,b+side,b-side,a-side)

func _build_chunk(key: String,data: Dictionary,incremental: bool=false) -> void:
    var node := Node3D.new()
    add_child(node)
    var slice_started:=Time.get_ticks_usec()
    var peak_slice_usec:int=0
    var chunk_started:=slice_started
    if incremental:
        node.hide()
        pending_chunks[key]=node
    var controls:=Node3D.new()
    controls.name="RoadControls"
    node.add_child(controls)
    for record in data.get("controls",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        Signals.create(controls,record)
    var detail=Architecture.new()
    var ducale:=Landscape.polygon(land_records.get("square-33439855",{}).get("points",[]))
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _build_land(node,key,data,detail)
    var walls := PackedVector3Array()
    var roofs := PackedVector3Array()
    var flat_roofs := PackedVector3Array()
    var roads := PackedVector3Array()
    var stone_roads := PackedVector3Array()
    var dirt_roads := PackedVector3Array()
    var rails := PackedVector3Array()
    var water := PackedVector3Array()
    for record in data.get("water",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        _strip(water,record,0.012)
    for feature in data.get("buildings",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        var points: Array=feature["points"]
        var h := float(feature["height"])
        var polygon := PackedVector2Array()
        for p in points:polygon.append(Vector2(float(p[0]),float(p[1])))
        var triangles := Geometry2D.triangulate_polygon(polygon)
        if triangles.is_empty():continue
        var custom_tower: bool=detail.bramante_tower(feature)
        if custom_tower:h=30.5
        for i in range(points.size()):
            var a := _point(points[i],0)
            var b := _point(points[(i+1)%points.size()],0)
            if a.distance_squared_to(b)<0.0001:continue
            _quad(walls,a,b,b+Vector3.UP*h,a+Vector3.UP*h)
            # Both faces are solid, including on the exterior irrespective of OSM winding.
            _quad(walls,b,a,a+Vector3.UP*h,b+Vector3.UP*h)
        if custom_tower:continue
        detail.facade(feature,ducale)
        if bool(feature.get("bramante_base",false)):continue
        for run in feature.get("ducale_porticoes",{}).values():
            for column in run["columns"]:
                for i in range(column.size()):
                    var ca:=_point(column[i],0)
                    var cb:=_point(column[(i+1)%column.size()],0)
                    _quad(walls,ca,cb,cb+Vector3.UP*2.5,ca+Vector3.UP*2.5)
                    _quad(walls,cb,ca,ca+Vector3.UP*2.5,cb+Vector3.UP*2.5)
        var pitched: PackedVector3Array=detail.pitched_roof(feature)
        if not pitched.is_empty():
            roofs.append_array(pitched)
        else:
            for i in triangles:
                if Architecture.roof_kind(str(feature.get("kind","yes")))=="flat":
                    flat_roofs.append(_point(points[i],h))
                else:
                    roofs.append(_point(points[i],h))
    # Upper storeys bridge the carved pedestrian corridor without sealing it.
    var passage_walls:=PackedVector3Array()
    var passage_ceiling:=PackedVector3Array()
    for passage in data.get("passage_roofs",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        var outline:=Landscape.polygon(passage.get("points",[]))
        var bottom:=float(passage.get("clearance",3.2))
        var top:=float(passage.get("height",5.0))
        var tris:=Geometry2D.triangulate_polygon(outline)
        if passage.has("bramante_original"):
            if detail.bramante_tower(passage["bramante_original"],bottom):
                for i in tris:
                    passage_ceiling.append(Vector3(outline[i].x,bottom,outline[i].y))
                continue
        for i in range(outline.size()):
            var p:=outline[i]
            var q:=outline[(i+1)%outline.size()]
            var a:=Vector3(p.x,bottom,p.y)
            var b:=Vector3(q.x,bottom,q.y)
            var c:=Vector3(q.x,top,q.y)
            var d:=Vector3(p.x,top,p.y)
            _quad(passage_walls,a,b,c,d)
            _quad(passage_walls,b,a,d,c)
        for i in tris:
            passage_ceiling.append(Vector3(outline[i].x,bottom,outline[i].y))
            flat_roofs.append(Vector3(outline[i].x,top,outline[i].y))
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,passage_walls,_material(Color("#c4b29b")),true)
    if not detail_materials.has("stone"):detail_materials["stone"]=_detail_material("stone")
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,passage_ceiling,detail_materials["stone"],true)
    for record in data.get("roads",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        var surface:=str(record.get("surface",""))
        var kind:=str(record.get("kind",""))
        if surface in ["paving_stones","sett","cobblestone","unhewn_cobblestone"]:
            _strip(stone_roads,record,0.026)
        elif surface in ["gravel","fine_gravel","ground","dirt","earth","grass","unpaved","compacted","sand"] or (surface.is_empty() and kind in ["track","path"]) or Landscape.castle_path(record,castle_precinct):
            _strip(dirt_roads,record,0.024)
        else:
            _strip(roads,record,0.025)
        detail.road(record)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _street_signs(node,data.get("roads",[]),data.get("buildings",[]))
    for record in data.get("trees",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        detail.tree(record)
    for record in data.get("benches",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        detail.bench(record)
    for record in city.get("ducale_lamps",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        var point: Array=record["point"]
        var lamp_cell: String="%s,%s" % [floori(float(point[0])/chunk_size),floori(float(point[1])/chunk_size)]
        if lamp_cell==key:detail.ducale_lamp(record)
    for table in city.get("ducale_tables",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        var point: Array=table["point"]
        var table_cell: String="%s,%s" % [floori(float(point[0])/chunk_size),floori(float(point[1])/chunk_size)]
        if table_cell!=key:continue
        detail.ducale_table(table)
        # Same conservative occupied rectangle as the Java FOOTPRINT record.
        var furniture:=StaticBody3D.new()
        var collision:=CollisionShape3D.new()
        var shape:=BoxShape3D.new()
        shape.size=Vector3(1.8,.82,1.8)
        collision.shape=shape
        furniture.position=Vector3(float(point[0]),.442,float(point[1]))
        furniture.add_child(collision)
        node.add_child(furniture)
    node.set_meta("lamp_positions",detail.lamp_positions)
    for record in data.get("rail",[]):
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        _strip(rails,record,0.035)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,walls,wall_material,true,false)
    for kind in detail.batches:
        if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
            peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
            await get_tree().process_frame
            if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
            slice_started=Time.get_ticks_usec()
        if not detail_materials.has(kind):detail_materials[kind]=_detail_material(kind)
        _surface(node,detail.batches[kind],detail_materials[kind],false)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,roofs,roof_material,false)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,flat_roofs,flat_roof_material,false)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,roads,road_material,false)
    for kind in ["stone_road","dirt_road"]:
        if not detail_materials.has(kind):detail_materials[kind]=_detail_material(kind)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,stone_roads,detail_materials["stone_road"],false)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,dirt_roads,detail_materials["dirt_road"],false)
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,rails,rail_material,false)
    if not detail_materials.has("waterway"):detail_materials["waterway"]=Architecture.material("waterway")
    if incremental and Time.get_ticks_usec()-slice_started>=STREAM_SLICE_USEC:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        await get_tree().process_frame
        if not is_instance_valid(node) or pending_chunks.get(key)!=node:return
        slice_started=Time.get_ticks_usec()
    _surface(node,water,detail_materials["waterway"],false)
    if incremental:
        peak_slice_usec=maxi(peak_slice_usec,Time.get_ticks_usec()-slice_started)
        pending_chunks.erase(key)
        node.show()
        print("City prefetch: cell=",key,", elapsed_ms=",float(Time.get_ticks_usec()-chunk_started)/1000.0,", max_slice_ms=",float(peak_slice_usec)/1000.0)
    chunks[key]=node

func _detail_material(kind: String) -> StandardMaterial3D:
    var mat:=Architecture.material(kind)
    var texture_kind:=Architecture.texture_kind(kind)
    if surface_textures.has(texture_kind):
        var scale: float=.55 if texture_kind=="paving" else (.60 if texture_kind=="brick" else .32)
        var strength: float=.25 if texture_kind=="stucco" else .55
        Textures.surface(mat,surface_textures[texture_kind],scale,relief_textures.get(texture_kind),strength)
    return mat

func _street_signs(node: Node3D,records: Array,buildings: Array) -> void:
    # Italian-style wall plaques. Never add a pole or a floating street name.
    var used: Dictionary={}
    var mounted: Array[Vector2]=[]
    var stone:=_material(Color("#dedbd0"))
    var edge:=_material(Color("#777a79"))
    for record in records:
        if used.size()>=6:break
        var name:=str(record.get("name","")).strip_edges()
        if name.is_empty() or used.has(name) or not Architecture.street_sign_candidate(record):continue
        var a:=_point(record["a"],0)
        var b:=_point(record["b"],0)
        var road:=Vector2(b.x-a.x,b.z-a.z).normalized()
        var road_a:=Vector2(a.x,a.z)
        var road_b:=Vector2(b.x,b.z)
        var best: Dictionary={}
        var score:=14.0
        for feature in buildings:
            if float(feature.get("height",0))<3.3:continue
            var polygon:=Landscape.polygon(feature.get("points",[]))
            if polygon.size()<3:continue
            var winding:=0.0
            for i in range(polygon.size()):winding+=polygon[i].cross(polygon[(i+1)%polygon.size()])
            for i in range(polygon.size()):
                var p:=polygon[i]
                var q:=polygon[(i+1)%polygon.size()]
                if p.distance_to(q)<3.2:continue
                var tangent: Vector2=(q-p).normalized()
                if absf(tangent.dot(road))<0.55:continue
                var normal:=Vector2(tangent.y,-tangent.x) if winding>=0 else Vector2(-tangent.y,tangent.x)
                var at:=p.lerp(q,clampf(1.6/p.distance_to(q),0.18,0.45))
                var street:=Geometry2D.get_closest_point_to_segment(at,road_a,road_b)
                var distance:=at.distance_to(street)
                if distance<0.5 or distance>=score or normal.dot((street-at).normalized())<0.5:continue
                var occupied:=false
                for previous in mounted:
                    if previous.distance_to(at)<2.4:occupied=true;break
                if occupied:continue
                score=distance
                best={"at":at,"normal":normal}
        if best.is_empty():continue
        var at: Vector2=best["at"]
        var normal: Vector2=best["normal"]
        var plate:=Node3D.new()
        plate.position=Vector3(at.x+normal.x*0.14,2.72,at.y+normal.y*0.14)
        plate.rotation.y=atan2(normal.x,normal.y)
        node.add_child(plate)
        var width:=clampf(float(name.length())*0.037+0.25,0.65,1.65)
        for layer in range(2):
            var board:=MeshInstance3D.new()
            var mesh:=BoxMesh.new()
            mesh.size=Vector3(width-float(layer)*0.055,0.34-float(layer)*0.055,0.035)
            board.mesh=mesh
            board.material_override=edge if layer==0 else stone
            board.position.z=float(layer)*0.02
            plate.add_child(board)
        var label:=Label3D.new()
        label.text=name.to_upper()
        label.font_size=48
        label.pixel_size=minf(0.00165,width/maxf(1.0,float(name.length())*30.0))
        label.outline_size=0
        label.modulate=Color("#303e51")
        label.position.z=0.045
        plate.add_child(label)
        mounted.append(at)
        used[name]=true

func _sync_square_festival(pos: Vector2,holiday: String) -> void:
    var polygon:=Landscape.polygon(land_records.get("square-33439855",{}).get("points",[]))
    if holiday.is_empty() or polygon.size()<3 or not room.is_empty():
        if is_instance_valid(square_festival):square_festival.hide()
        return
    var center:=Vector2.ZERO
    for v in polygon:center+=v
    center/=float(polygon.size())
    if pos.distance_to(center)>180:
        if is_instance_valid(square_festival):square_festival.hide()
        return
    if not is_instance_valid(square_festival) or square_festival_key!=holiday:
        if is_instance_valid(square_festival):square_festival.queue_free()
        square_festival=Node3D.new()
        add_child(square_festival)
        square_festival.position=Vector3(center.x,0,center.y)
        FamilyScenery.square(square_festival,holiday)
        square_festival_key=holiday
    square_festival.show()

func _build_land(node: Node3D,key: String,data: Dictionary,detail) -> void:
    var coords:=key.split(",")
    var cell:=Vector2i(int(coords[0]),int(coords[1]))
    var nearby: Array=[]
    for x in range(cell.x-1,cell.x+2):
        for y in range(cell.y-1,cell.y+2):
            nearby.append(city["chunks"].get("%s,%s" % [x,y],{}))
    var batches: Dictionary={}
    var tree_sites: Dictionary={}
    var playground_built:=false
    for id in data.get("land",[]):
        if not land_records.has(id):continue
        var area: Dictionary=land_records[id]
        var kind:="ducale_square" if str(id)=="square-33439855" else str(area["kind"])
        for part in Landscape.pieces(area["points"],cell,chunk_size):
            var triangles:=Geometry2D.triangulate_polygon(part)
            if triangles.is_empty():continue
            if not batches.has(kind):batches[kind]=PackedVector3Array()
            var verts: PackedVector3Array=batches[kind]
            var level: float=0.031 if kind in ["paved_square","ducale_square"] else (0.009 if kind=="water" else 0.004)
            for i in triangles:verts.append(Vector3(part[i].x,level,part[i].y))
            batches[kind]=verts
            if kind=="park" and not playground_built:
                var site:=FamilyScenery.park_site(part,triangles,nearby)
                if site!=Vector2.INF and not Landscape.castle_contains(site,castle_precinct):
                    var playground:=Node3D.new()
                    playground.position=Vector3(site.x,0,site.y)
                    node.add_child(playground)
                    FamilyScenery.playground(playground)
                    playground_built=true
            if kind not in ["forest","orchard"]:continue
            # Stable sparse canopy, capped per tile and kept away from mapped paths.
            for x in range(8,int(chunk_size),16):
                for y in range(8,int(chunk_size),16):
                    if tree_sites.size()>=64:break
                    var site:=Vector2(cell)*chunk_size+Vector2(x,y)
                    var site_key:=Vector2i(x,y)
                    if tree_sites.has(site_key) or not Geometry2D.is_point_in_polygon(site,part):continue
                    if not Landscape.clear_of_paths(site,nearby):continue
                    tree_sites[site_key]=true
                    detail.tree({"id":"land-%s-%s-%s" % [key,x,y],"point":[site.x,site.y]})
    for kind in batches:
        if not land_materials.has(kind):
            land_materials[kind]=Landscape.material(kind)
            if kind=="ducale_square":
                var polygon:=Landscape.polygon(land_records.get("square-33439855",{}).get("points",[]))
                if polygon.size()>=3:
                    var axis:=Vector2.RIGHT
                    var longest:=0.0
                    for i in range(polygon.size()):
                        var segment:=polygon[(i+1)%polygon.size()]-polygon[i]
                        if segment.length_squared()>longest:
                            longest=segment.length_squared()
                            axis=segment.normalized()
                    var side:=Vector2(-axis.y,axis.x)
                    var lo:=Vector2(INF,INF)
                    var hi:=Vector2(-INF,-INF)
                    for vertex in polygon:
                        var projected:=Vector2(vertex.dot(axis),vertex.dot(side))
                        lo=lo.min(projected)
                        hi=hi.max(projected)
                    var middle: Vector2=(lo+hi)*0.5
                    var mat: ShaderMaterial=land_materials[kind]
                    mat.set_shader_parameter("square_center",axis*middle.x+side*middle.y)
                    mat.set_shader_parameter("square_axis",axis)
                    mat.set_shader_parameter("square_length",hi.x-lo.x)
                    mat.set_shader_parameter("square_width",hi.y-lo.y)
        _surface(node,batches[kind],land_materials[kind],false,true,true)

# Subtract an axis-aligned ramp opening from convex land triangles.
# The four disjoint pieces avoid filling holes as ordinary outer polygons.
func _parking_half(poly: PackedVector3Array,axis: int,bound: float,less: bool) -> PackedVector3Array:
    var result:=PackedVector3Array()
    if poly.is_empty():return result
    var prev: Vector3=poly[poly.size()-1]
    var prev_in: bool=prev[axis]<=bound if less else prev[axis]>=bound
    for at in poly:
        var inside: bool=at[axis]<=bound if less else at[axis]>=bound
        if inside!=prev_in:
            var f: float=(bound-prev[axis])/(at[axis]-prev[axis])
            result.append(prev.lerp(at,f))
        if inside:result.append(at)
        prev=at
        prev_in=inside
    return result

func _parking_land_mesh(source: PackedVector3Array) -> ArrayMesh:
    var vertices:=PackedVector3Array()
    if parking_holes_cache.is_empty():
        vertices=source
    else:
        for i in range(0,source.size(),3):
            var pieces: Array[PackedVector3Array]=[PackedVector3Array([source[i],source[i+1],source[i+2]])]
            for hole in parking_holes_cache:
                var next: Array[PackedVector3Array]=[]
                for poly in pieces:
                    var bounds:=Rect2(Vector2(poly[0].x,poly[0].z),Vector2.ZERO)
                    for v in poly:bounds=bounds.expand(Vector2(v.x,v.z))
                    if not bounds.intersects(hole):
                        next.append(poly)
                        continue
                    var left:=_parking_half(poly,0,hole.position.x,true)
                    var right:=_parking_half(poly,0,hole.end.x,false)
                    var middle:=_parking_half(_parking_half(poly,0,hole.position.x,false),0,hole.end.x,true)
                    var top:=_parking_half(middle,2,hole.position.y,true)
                    var bottom:=_parking_half(middle,2,hole.end.y,false)
                    for part in [left,right,top,bottom]:
                        if part.size()>=3:next.append(part)
                pieces=next
            for poly in pieces:
                for n in range(1,poly.size()-1):
                    vertices.append(poly[0])
                    vertices.append(poly[n])
                    vertices.append(poly[n+1])
    if vertices.is_empty():return null
    var builder:=SurfaceTool.new()
    builder.begin(Mesh.PRIMITIVE_TRIANGLES)
    for v in vertices:builder.add_vertex(v)
    builder.generate_normals()
    return builder.commit()

func _surface(parent: Node3D,vertices: PackedVector3Array,material: Material,collision: bool,visual: bool=true,parking_land: bool=false) -> void:
    if vertices.is_empty():return
    var instance := MeshInstance3D.new()
    if parking_land:
        # Land needs the clipped mesh, not a second, discarded uncut mesh.
        instance.set_meta("parking_land_source",vertices)
        instance.mesh=_parking_land_mesh(vertices)
    else:
        var builder := SurfaceTool.new()
        builder.begin(Mesh.PRIMITIVE_TRIANGLES)
        for v in vertices:builder.add_vertex(v)
        builder.generate_normals()
        instance.mesh=builder.commit()
    instance.material_override=material
    instance.visible=visual
    parent.add_child(instance)
    if collision:
        instance.create_trimesh_collision()

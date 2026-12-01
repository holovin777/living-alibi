extends Node3D
## Java owns the roster, schedule and route position; this node only renders nearby results.
var people: Dictionary={}
var http: HTTPRequest
var elapsed:=1.0
var connected:=false
var has_snapshot:=false
var population:=0
var commuting:=0
var day:=1
var minute:=0
var traffic: Node3D
var enabled:=false
var world: Dictionary={}
var action_http: HTTPRequest
var last_message:=""
signal first_snapshot(point: Vector2)
signal interior_changed(room: Dictionary)
var room: Dictionary={}
var first:=true
var life_key:=""
var last_health_report:=""
var office_remark: Dictionary={}
var remark_seen:=""
var remark_time:=0.0
var remark_label: Label3D
var action_pending:=false
var pending_action_label:=""
var action_started_msec:int=0
var awaiting_home_snapshot:=false
var custody_fast_forward:=false
var custody_retry_after_msec:int=0
var custody_retry_count:int=0
var custody_start_remaining:int=0
const WALK_SPEED=1.55
const CharacterMotion=preload("res://scripts/GeoTraffic.gd")
const TALK_RANGE=6.0
const SPEECH_TIMEOUT=145.0
const HttpReply=preload("res://scripts/GeoHttpReply.gd")
var conversation_id:=""
var conversation_remaining:=0.0
var driving: Dictionary={}
var driving_request:=false
var drive_needs_status:=false
signal drive_pose(pose: Dictionary)
signal dialogue_reply(message: String, ok: bool, ended: bool)
signal home_action_completed(id: String)
var dialogue_speaker: String=""
var dialogue_speech: String=""
var speech_request:=false
var speaking_id:=""
var speaking_remaining:=0.0
var pedestrian_shape:=SphereShape3D.new()
var navigation_graph
var terrain
signal pedestrian_hit
var impact_serial: int=-1

func configure(source: Node3D, use_server: bool) -> void:
    traffic=source
    pedestrian_shape.radius=0.28
    enabled=use_server
    if not enabled:return
    http=HTTPRequest.new()
    http.timeout=12.0
    add_child(http)
    http.request_completed.connect(_received)
    action_http=HTTPRequest.new()
    action_http.timeout=30.0
    add_child(action_http)
    action_http.request_completed.connect(_action_received)

func _walk_clear(at: Vector3,step: Vector3) -> bool:
    if step.length_squared()<0.000001:return true
    var query:=PhysicsShapeQueryParameters3D.new()
    query.shape=pedestrian_shape
    query.transform=Transform3D(Basis.IDENTITY,at+Vector3.UP*0.7)
    query.motion=step
    query.collision_mask=1
    var state:=get_world_3d().direct_space_state
    var fractions:=state.cast_motion(query)
    if fractions.size()>0 and fractions[0]<0.99:return false
    query.transform.origin+=step
    query.motion=Vector3.ZERO
    return state.intersect_shape(query,1).is_empty()

func _ground_y(point: Vector2,offset: float=.05) -> float:
    return float(terrain.height_at(point))+offset if terrain!=null else offset

func _surface_step(at: Vector3,step: Vector3) -> Vector3:
    if terrain==null or terrain.triangles.is_empty():return step
    var next:=at+step
    next.y=_ground_y(Vector2(next.x,next.z))
    return next-at

func _walk_step(node: Node3D,goal: Vector3,delta: float,record: Dictionary) -> Vector3:
    var flat_goal:=Vector3(goal.x,node.position.y,goal.z) if terrain!=null and not terrain.triangles.is_empty() else goal
    var direct:=_surface_step(node.position,node.position.move_toward(flat_goal,delta*WALK_SPEED)-node.position)
    if _walk_clear(node.position,direct):
        record.erase("detour")
        return direct
    var path: PackedVector2Array=record.get("detour",PackedVector2Array())
    var cooldown: float=float(record.get("detour_wait",0.0))-delta
    record["detour_wait"]=cooldown
    if path.is_empty() and cooldown<=0.0 and navigation_graph!=null:
        path=navigation_graph.route(Vector2(node.position.x,node.position.z),Vector2(goal.x,goal.z),"walk")
        record["detour_wait"]=3.0
    while not path.is_empty() and Vector2(node.position.x,node.position.z).distance_to(path[0])<0.6:
        path.remove_at(0)
    record["detour"]=path
    if not path.is_empty():
        var next:=Vector3(path[0].x,node.position.y,path[0].y)
        var detour:=_surface_step(node.position,node.position.move_toward(next,delta*WALK_SPEED)-node.position)
        if _walk_clear(node.position,detour):return detour
    for angle in [0.7,-0.7,1.35,-1.35]:
        var side:=_surface_step(node.position,direct.rotated(Vector3.UP,float(angle)))
        if _walk_clear(node.position,side):return side
    return Vector3.ZERO

func _blood(node: Node3D,record: Dictionary) -> void:
    if record.has("blood"):return
    var stain:=MeshInstance3D.new()
    var disk:=CylinderMesh.new()
    disk.top_radius=0.36
    disk.bottom_radius=0.36
    disk.height=0.008
    disk.radial_segments=12
    stain.mesh=disk
    var material:=StandardMaterial3D.new()
    material.albedo_color=Color("#762221")
    material.roughness=0.92
    stain.material_override=material
    node.add_child(stain)
    stain.top_level=true
    stain.global_position=Vector3(node.global_position.x,_ground_y(Vector2(node.global_position.x,node.global_position.z),.035),node.global_position.z)
    stain.scale=Vector3(1.25,1,0.7)
    record["blood"]=stain

# Short local reaction only: the Java schedule and identity remain unchanged.
func alert_near(origin: Vector2,radius: float,urgent: bool=false) -> void:
    if not room.is_empty():return
    for id in people:
        var record: Dictionary=people[id]
        if str(record.get("pose","STAND"))=="FALLEN":continue
        var node: Node3D=record["node"]
        var offset:=Vector2(node.position.x,node.position.z)-origin
        if offset.length()>radius:continue
        record["alert_time"]=2.0 if urgent else 0.85
        record["alert_origin"]=origin
        record["alert_urgent"]=urgent

func update_residents(pos: Vector2,delta: float) -> void:
    if not enabled:return
    elapsed+=delta
    speaking_remaining=maxf(0.0,speaking_remaining-delta)
    if not speech_request:conversation_remaining=maxf(0.0,conversation_remaining-delta)
    if conversation_remaining<=0.0:conversation_id=""
    _update_remark(pos,delta)
    if drive_needs_status and not bool(driving.get("active",false)) and not action_pending and elapsed>=1.0:
        elapsed=0.0
        drive_command("status",pos)
    # Each successful batch must be followed by a fresh authoritative snapshot.
    # Never queue another batch after release, error or cancellation.
    if custody_fast_forward and connected and not action_pending and not awaiting_home_snapshot and http.get_http_client_status()==HTTPClient.STATUS_DISCONNECTED and action_http.get_http_client_status()==HTTPClient.STATUS_DISCONNECTED and Time.get_ticks_msec()>=custody_retry_after_msec:
        if not bool(world.get("confined",false)):
            _stop_custody_fast_forward("released")
        elif not _action("action",{"id":"custody-fast-forward","x":pos.x,"z":pos.y}):
            # A busy HTTPRequest or transient request-start error is not a cancellation.
            custody_retry_after_msec=Time.get_ticks_msec()+1000
            awaiting_home_snapshot=true
            print("Custody fast-forward: retry after fresh snapshot")
    var poll_interval: float=2.0 if bool(driving.get("active",false)) else 1.0
    if elapsed>=poll_interval and not action_pending and http.get_http_client_status()==HTTPClient.STATUS_DISCONNECTED:
        elapsed=0
        http.request("http://127.0.0.1:8091/geo/nearby?x=%.3f&z=%.3f&conversation=%s" % [pos.x,pos.y,conversation_id.uri_encode()])
    for id in people:
        var record: Dictionary=people[id]
        var node: Node3D=record["node"]
        var goal: Vector3=record["goal"]
        var direction:=goal-node.position
        if room.is_empty() and str(record.get("pose","STAND"))!="TERRACE_SIT":
            var offset:=Vector2(node.position.x,node.position.z)-pos
            if offset.length()<0.85 and offset.length()>0.01:
                var step:=offset.normalized()*(0.85-offset.length())*2.0
                direction+=Vector3(step.x,0,step.y)
                goal=node.position+direction
        var pose:=str(record.get("pose","STAND"))
        if pose=="SLEEP" and not room.is_empty():
            record["last_visual_pose"]="SLEEP"
            node.position=goal
            node.rotation=Vector3(-PI/2.0,float(record.get("heading",0)),0)
            for limb in ["ArmL","ArmR","LegL","LegR"]:
                node.get_node(limb).rotation.x=0.0
            CharacterMotion.joint_pose(node,0.0,0.0)
            continue
        if str(record.get("last_visual_pose",""))=="SLEEP":node.rotation.x=0.0
        if str(record.get("last_visual_pose",""))=="TERRACE_SIT" and pose=="STAND":
            # The seated actor is inside the conservative furniture collision box.
            # Stand at the validated aisle side before normal collision-aware walking.
            var old_heading:=float(record.get("seat_heading",0))
            var exit_offset:=Vector3(sin(old_heading),0,cos(old_heading))*.81
            node.position+=exit_offset
            node.position.y=_ground_y(Vector2(node.position.x,node.position.z))
            direction=goal-node.position
        if str(record.get("last_visual_pose",""))=="TERRACE_SERVE" and pose!="TERRACE_SERVE":node.rotation.x=0
        record["last_visual_pose"]=pose
        if pose=="FALLEN":
            if room.is_empty() and Vector2(node.position.x,node.position.z).distance_to(pos)<35.0:
                if not record.has("ragdoll"):
                    var rag=preload("res://scripts/GeoPedestrianRagdoll.gd").new()
                    node.add_child(rag)
                    rag.configure(node)
                    record["ragdoll"]=rag
                    record["fall"]=1.0
                _blood(node,record)
                continue
            if record.has("ragdoll"):continue
            var fall: float=minf(1.0,float(record.get("fall",0.0))+delta*3.0)
            record["fall"]=fall
            node.rotation.x=lerpf(0.0,-PI*0.5,smoothstep(0.0,1.0,fall))
            node.position.y=_ground_y(Vector2(node.position.x,node.position.z),.18 if fall>0.8 else .05) if room.is_empty() else (.18 if fall>0.8 else .05)
            if fall>0.75 and room.is_empty():_blood(node,record)
            continue
        if record.has("ragdoll"):
            record["ragdoll"].restore()
            record.erase("ragdoll")
        if float(record.get("fall",0.0))>0.0:
            var recover: float=maxf(0.0,float(record["fall"])-delta*1.5)
            record["fall"]=recover
            node.rotation.x=-PI*0.5*recover
            node.position.y=_ground_y(Vector2(node.position.x,node.position.z),lerpf(.05,.18,recover)) if room.is_empty() else lerpf(.05,.18,recover)
            if recover>0.0:continue
            if record.has("blood"):
                record["blood"].queue_free()
                record.erase("blood")
        var left: Node3D=node.get_node("ArmL")
        var right: Node3D=node.get_node("ArmR")
        var leg_l: Node3D=node.get_node("LegL")
        var leg_r: Node3D=node.get_node("LegR")
        record["phase"]=float(record["phase"])+delta*3.0
        var wave:=sin(float(record["phase"]))
        CharacterMotion.joint_pose(node,0.0,0.0,pose in ["TERRACE_SIT","CAFE_SIT","STUDY"])
        var alert: float=maxf(0.0,float(record.get("alert_time",0.0))-delta)
        record["alert_time"]=alert
        if pose=="TERRACE_SIT":
            var heading:=float(record.get("heading",0))
            record["seat_heading"]=heading
            # Both seated and standing poses share the authoritative NPC identity.
            node.position=goal
            node.rotation.y=heading
            leg_l.rotation.x=-1.15
            leg_r.rotation.x=-1.15
            left.rotation.x=-.35
            right.rotation.x=-.4-.55*maxf(0.0,sin(float(record["phase"])*.35))
        elif pose in ["TERRACE_WAIT","TERRACE_SERVE"]:
            if direction.length()>.06:
                var step: Vector3=_walk_step(node,goal,delta,record)
                node.position+=step
                if step.length_squared()>.000001:
                    node.rotation.y=atan2(-step.x,-step.z)
                    leg_l.rotation.x=wave*.3
                    leg_r.rotation.x=-wave*.3
                else:
                    leg_l.rotation.x=0
                    leg_r.rotation.x=0
            else:
                node.rotation.y=lerp_angle(node.rotation.y,float(record.get("heading",0)),minf(1.0,delta*6.0))
                leg_l.rotation.x=0
                leg_r.rotation.x=0
            left.rotation.x=-1.15
            right.rotation.x=-1.15
            if pose=="TERRACE_SERVE" and direction.length()<=.10:
                right.rotation.x=-1.15-.35*maxf(0.0,wave)
                node.rotation.x=.08*maxf(0.0,wave)
            else:node.rotation.x=0
        elif alert>0.0 and id!=conversation_id and room.is_empty():
            var origin: Vector2=record.get("alert_origin",pos)
            var toward:=origin-Vector2(node.position.x,node.position.z)
            if toward.length()>0.1:node.rotation.y=lerp_angle(node.rotation.y,atan2(-toward.x,-toward.y),minf(1.0,delta*9.0))
            var urgent: bool=bool(record.get("alert_urgent",false))
            leg_l.rotation.x=0.0
            leg_r.rotation.x=0.0
            left.rotation.x=lerpf(left.rotation.x,-0.6 if urgent else -0.15,minf(delta*8.0,1.0))
            right.rotation.x=lerpf(right.rotation.x,-0.9 if urgent else -0.25,minf(delta*8.0,1.0))
        elif id==conversation_id and bool(record.get("talkable",false)):
            var toward:=pos-Vector2(node.position.x,node.position.z)
            var thinking:=speech_request
            var phase:=float(record["phase"])
            var glance:=sin(phase*0.16)*0.20 if thinking else 0.0
            if toward.length()>0.1:node.rotation.y=lerp_angle(node.rotation.y,atan2(-toward.x,-toward.y)+glance,minf(1.0,delta*7.0))
            leg_l.rotation.x=0
            leg_r.rotation.x=0
            left.rotation.x=wave*0.06
            right.rotation.x=-wave*0.06
            if thinking:
                # Brief, smooth gestures while the asynchronous reply is pending.
                var gesture:=pow(maxf(0.0,sin(phase*0.27)),4.0)
                right.rotation.x=-0.42*gesture-wave*0.035
                left.rotation.x=-0.12*gesture+wave*0.035
        elif pose=="EXERCISE" and direction.length()<=0.12:
            node.rotation.y=float(record.get("heading",0))
            leg_l.rotation.x=wave*0.13
            leg_r.rotation.x=-wave*0.13
            left.rotation.x=-0.85+wave*0.68
            right.rotation.x=-0.85-wave*0.68
        elif not room.is_empty() and pose=="BAY_REPAIR":
            node.position=node.position.move_toward(goal,delta*WALK_SPEED)
            node.rotation.y=float(record.get("heading",0))
            leg_l.rotation.x=0.0
            leg_r.rotation.x=0.0
            left.rotation.x=-.8+wave*.15
            right.rotation.x=-1.05+wave*.42
        elif not room.is_empty() and pose=="CAFE_SIT":
            node.position=goal
            node.rotation.y=float(record.get("heading",0))
            leg_l.rotation.x=-1.15
            leg_r.rotation.x=-1.15
            left.rotation.x=-.35
            right.rotation.x=-.4-.55*maxf(0.0,sin(float(record["phase"])*.35))
        elif not room.is_empty() and pose!="STAND" and pose!="EXERCISE":
            node.position=node.position.move_toward(goal,delta*WALK_SPEED)
            node.rotation.y=float(record.get("heading",0))
            leg_l.rotation.x=-1.15 if pose=="STUDY" else 0.0
            leg_r.rotation.x=-1.15 if pose=="STUDY" else 0.0
            left.rotation.x=0 if pose=="GUARD" else -0.8+wave*0.15
            right.rotation.x=0 if pose=="GUARD" else ((-1.4+wave*0.45) if pose=="TEACH" else (-0.8-wave*0.28))
        elif direction.length()>0.03:
            var step: Vector3=_walk_step(node,goal,delta,record) if room.is_empty() else node.position.move_toward(goal,delta*WALK_SPEED)-node.position
            node.position+=step
            if step.length_squared()<0.000001:
                leg_l.rotation.x=0.0
                leg_r.rotation.x=0.0
                left.rotation.x=0.0
                right.rotation.x=0.0
                continue
            node.rotation.y=lerp_angle(node.rotation.y,atan2(-step.x,-step.z),minf(1.0,delta*12.0))
            var distance:=Vector2(step.x,step.z).length()
            var gait: float=float(record.get("gait_phase",0.0))+distance*4.5
            record["gait_phase"]=gait
            CharacterMotion.walk_pose(node,gait,clampf(distance/maxf(delta,.001)/WALK_SPEED,0.0,1.5))
        else:
            leg_l.rotation.x=0
            leg_r.rotation.x=0
            left.rotation.x=0
            right.rotation.x=0
        var mouth:=node.get_node_or_null("Mouth") as Node3D
        var speaking: bool=str(id)==speaking_id and speaking_remaining>0.0
        if mouth!=null:mouth.scale.y=0.013*(1.0+absf(sin(float(record["phase"])*4.0))*1.4) if speaking else 0.013
        if speaking and id==conversation_id:right.rotation.x=-0.25+wave*0.18

func _received(result: int,code: int,_headers: PackedStringArray,body: PackedByteArray) -> void:
    if action_pending and not driving_request:return
    awaiting_home_snapshot=false
    if result!=HTTPRequest.RESULT_SUCCESS or code!=200:
        if speech_request:return
        _offline()
        return
    var parsed=JSON.parse_string(body.get_string_from_utf8())
    if not parsed is Dictionary or not parsed.get("residents") is Array:
        _offline()
        return
    connected=true
    has_snapshot=true
    traffic.set_java_population(true)
    var newly_confined:=bool(parsed.get("confined",false)) and not bool(world.get("confined",false))
    var newly_released:=bool(world.get("confined",false)) and not bool(parsed.get("confined",false)) and str(parsed.get("justice",{}).get("status",""))=="RELEASED"
    world=parsed
    if custody_fast_forward and not bool(parsed.get("confined",false)):
        _stop_custody_fast_forward("released")
    var phase: String=str(parsed.get("life",{}).get("phase","UNKNOWN"))
    var report: String="health=%s alive=%s phase=%s hunger=%s thirst=%s" % [parsed.get("health","missing"),parsed.get("alive","missing"),phase,parsed.get("hunger","missing"),parsed.get("thirst","missing")]
    if report!=last_health_report:
        print("Life status: ",report," name=",parsed.get("life",{}).get("name")," actions=",parsed.get("actions",[]).map(func(a):return a.get("id","")))
        last_health_report=report
    var serial: int=int(parsed.get("pedestrianImpactSerial",0))
    if impact_serial>=0 and serial>impact_serial:pedestrian_hit.emit()
    impact_serial=serial
    if bool(parsed.get("confined",false)):
        if bool(driving.get("active",false)):
            driving.clear()
            drive_pose.emit({"active":false,"x":parsed["playerDistrict"]["x"],"z":parsed["playerDistrict"]["z"],"message":"Police detained you."})
        if newly_confined:last_message="Police detained you / Sei in custodia. Press F / Premi F."
    for remark in parsed.get("officeRemarks",[]):
        var key:=str(remark.get("id",""))
        if not key.is_empty() and key!=remark_seen:
            remark_seen=key
            office_remark=remark
            remark_time=6.0
    var next_room: Dictionary=parsed["interior"] if parsed.get("interior") is Dictionary else {}
    var room_changed: bool=str(next_room.get("id",""))!=str(room.get("id","")) or next_room.get("x")!=room.get("x") or next_room.get("z")!=room.get("z")
    if room_changed:
        room=next_room
        end_conversation()
        for record in people.values():record["node"].queue_free()
        people.clear()
        interior_changed.emit(room)
    if newly_released:last_message=preload("res://scripts/GeoLanguage.gd").choose("Sentence completed. You are free.","Pena scontata. Sei libero.")
    if parsed.get("playerDistrict") is Dictionary:
        var place: Dictionary=parsed["playerDistrict"]
        var life: Dictionary=parsed.get("life",{})
        var next_key:=str(life.get("phase","ADULT"))+":"+str(life.get("name",""))+":"+str(place.get("id",""))
        if room.is_empty() and not room_changed and not bool(driving.get("active",false)) and (first or (next_key!=life_key and (bool(parsed.get("rebirth",false)) or not life_key.begins_with("ADULT:")))):
            first_snapshot.emit(Vector2(float(place["x"]),float(place["z"])))
        first=false
        life_key=next_key
    population=int(parsed.get("population",0))
    commuting=int(parsed.get("commuting",0))
    var old_day:=day
    var old_minute:=minute
    day=int(parsed.get("day",1))
    minute=int(parsed.get("minute",0))
    if bool(parsed.get("confined",false)) and (old_day!=day or old_minute!=minute):
        print("Custody clock: day=",day," minute=",minute," remaining=",parsed.get("justice",{}).get("minutesRemaining",0)," hygiene=",parsed.get("hygiene","?"))
    var seen: Dictionary={}
    var accidents: Array[Vector2]=[]
    for person in parsed["residents"]:
        var id:=str(person["id"])
        var pose:=str(person.get("pose","STAND"))
        var goal:=Vector3(float(person["x"]),0.05 if room.is_empty() else (150.92 if pose=="SLEEP" else (149.93 if pose=="CAFE_SIT" else (149.84 if pose=="STUDY" else 150.05))),float(person["z"]))
        if room.is_empty():goal.y=_ground_y(Vector2(goal.x,goal.z),-.23 if pose=="TERRACE_SIT" else .05)
        seen[id]=true
        if not people.has(id):
            var profile: Dictionary=person.get("appearance",{}) if person.get("appearance") is Dictionary else {}
            var node: Node3D=traffic._person(profile,id)
            add_child(node)
            node.position=goal
            people[id]={"node":node,"goal":goal,"phase":0.0,"talkable":bool(person.get("talkable",false))}
        else:
            people[id]["goal"]=goal
            people[id]["talkable"]=bool(person.get("talkable",false))
        if pose=="FALLEN" and str(people[id].get("pose","STAND"))!="FALLEN":accidents.append(Vector2(goal.x,goal.z))
        people[id]["missed"]=0
        people[id]["activity"]=str(person.get("activity",""))
        people[id]["pose"]=pose
        people[id]["heading"]=float(person.get("heading",0))
        _appearance(people[id],person)
    for id in people.keys():
        if not seen.has(id):
            # Only one missed update is tolerated outdoors; never offer dialogue with a stale actor.
            if room.is_empty() and int(people[id].get("missed",0))==0:
                people[id]["missed"]=1
                people[id]["talkable"]=false
                continue
            people[id]["node"].queue_free()
            people.erase(id)
    for accident in accidents:alert_near(accident,12.0,true)

func _update_remark(pos: Vector2,delta: float) -> void:
    remark_time=maxf(0.0,remark_time-delta)
    var id:=str(office_remark.get("speakerId",""))
    if remark_time<=0 or str(room.get("id",""))!="OFFICE" or not people.has(id):
        if is_instance_valid(remark_label):remark_label.hide()
        return
    var actor: Node3D=people[id]["node"]
    if not is_instance_valid(remark_label):
        remark_label=Label3D.new()
        remark_label.billboard=BaseMaterial3D.BILLBOARD_ENABLED
        remark_label.font_size=36
        remark_label.pixel_size=0.0045
        remark_label.outline_size=8
        add_child(remark_label)
    remark_label.visible=pos.distance_to(Vector2(actor.position.x,actor.position.z))<=7
    remark_label.position=actor.position+Vector3.UP*2.05
    remark_label.text=str(office_remark.get("italian",""))

func _appearance(record: Dictionary,person: Dictionary) -> void:
    var node: Node3D=record["node"]
    var stage:=str(person.get("appearanceStage","ADULT"))
    var height:=1.0
    if stage=="PRESCHOOL":height=0.57
    elif stage=="CHILD":height=0.72
    elif stage=="TEEN":height=0.9
    var profile: Dictionary=person.get("appearance",{}) if person.get("appearance") is Dictionary else {}
    var build:=float(profile.get("build",100))/100.0
    var adult_height:=float(profile.get("height",100))/100.0
    var width:=0.62 if stage=="PRESCHOOL" else (0.75 if stage=="CHILD" else (0.88 if stage=="TEEN" else 1.0))
    if stage=="SENIOR":height=0.95
    node.scale=Vector3(build*width,adult_height*height,build*width)
    if str(record.get("hair_stage",""))!=stage:
        record["hair_stage"]=stage
        for child in node.get_children():
            if child is MeshInstance3D and child.has_meta("base_color"):
                var base: Color=child.get_meta("base_color")
                var shade:=base.lerp(Color("#d2d0c8"),0.75 if stage=="SENIOR" else (0.27 if stage=="MATURE" else 0.0))
                child.material_override=traffic._mat(shade)
    var outfit:=str(person.get("outfitVisual",""))
    var work:=str(person.get("workVisual",""))
    var signature:=outfit+":"+work
    if str(record.get("appearance",""))==signature:return
    record["appearance"]=signature
    var old:=node.get_node_or_null("Equipment")
    if old!=null:
        node.remove_child(old)
        old.queue_free()
    var equipment:=Node3D.new()
    equipment.name="Equipment"
    node.add_child(equipment)
    var cloth:=Color.TRANSPARENT
    match outfit:
        "DOCTOR_COAT":cloth=Color("#eeeae0")
        "SCRUBS":cloth=Color("#77b7ad")
        "TECHNICIAN":cloth=Color("#4b6681")
        "HIGH_VIS":cloth=Color("#e0ad42")
        "BAKER_APRON","CAFE_APRON":cloth=Color("#b9aa91")
        "FIREFIGHTER":cloth=Color("#373c43")
        "POLICE":cloth=Color("#294569")
    if cloth.a>0:traffic._box(equipment,Vector3(0.43,0.50,0.26),Vector3(0,1.04,0),cloth)
    if outfit=="BACKPACK":traffic._box(equipment,Vector3(0.29,0.35,0.16),Vector3(0,1.03,0.19),Color("#5d727c"))
    if work in ["PAPERS","TEACHING"]:traffic._box(equipment,Vector3(0.25,0.035,0.20),Vector3(0.23,0.88,-0.32),Color("#f4ead6"))
    elif work=="WRENCH":traffic._box(equipment,Vector3(0.07,0.05,0.25),Vector3(0.27,0.91,-0.32),Color("#9ca5ac"))
    elif work=="BREAD":traffic._box(equipment,Vector3(0.24,0.12,0.16),Vector3(0.22,0.92,-0.32),Color("#b58443"))
    elif work.begins_with("TRAY"):
        traffic._box(equipment,Vector3(.52,.035,.32),Vector3(0,1.10,-.43),Color("#45484b"))
        if work in ["TRAY","TRAY_ESPRESSO"]:
            var cups: Array=[-.13,.13] if work=="TRAY" else [0.0]
            for x in cups:
                traffic._box(equipment,Vector3(.15,.022,.15),Vector3(x,1.135,-.43),Color("#e3ded0"))
                traffic._box(equipment,Vector3(.09,.09,.09),Vector3(x,1.19,-.43),Color("#f6f0df"))
        elif work=="TRAY_WATER":
            traffic._box(equipment,Vector3(.075,.20,.075),Vector3(0,1.22,-.43),Color("#84b3c8"))
        elif work=="TRAY_BREAD":
            traffic._box(equipment,Vector3(.23,.026,.16),Vector3(0,1.14,-.43),Color("#e8e2d5"))
            traffic._box(equipment,Vector3(.19,.10,.12),Vector3(0,1.20,-.43),Color("#b58443"))
    elif work=="COFFEE":traffic._box(equipment,Vector3(0.13,0.14,0.13),Vector3(0.22,0.94,-0.32),Color("#e3ded0"))
    elif work=="CRATE":traffic._box(equipment,Vector3(0.36,0.22,0.25),Vector3(0,0.85,-0.32),Color("#ac875a"))

func enter_district(pos: Vector2,explicit_id: String="") -> void:
    if not connected or (explicit_id.is_empty() and room.is_empty() and not bool(world.get("canEnter",false))):return
    var destination: Dictionary=world.get("nearestDistrict",{})
    _action("enter",{"destination":destination.get("id","") if explicit_id.is_empty() else explicit_id,"x":pos.x,"z":pos.y})

func nearby_talker(pos: Vector2,available_only: bool=true,facing: Vector2=Vector2.ZERO) -> String:
    var best:=INF
    var id:=""
    for key in people:
        var record: Dictionary=people[key]
        if available_only and not bool(record.get("talkable",false)):continue
        var node: Node3D=record["node"]
        var offset:=Vector2(node.position.x,node.position.z)-pos
        var distance:=offset.length()
        if distance>TALK_RANGE:continue
        # The visible model can lag behind the authoritative route position.
        var goal: Vector3=record.get("goal",node.position)
        if Vector2(goal.x,goal.z).distance_to(pos)>TALK_RANGE+2.0:continue
        var alignment:=facing.dot(offset.normalized()) if not facing.is_zero_approx() and distance>0.1 else 1.0
        if alignment<0.25 and distance>2.5:continue
        var score:=distance+(1.0-alignment)*3.0
        if score<=best:
            best=score
            id=str(key)
    return id

func begin_conversation(id: String) -> void:
    conversation_id=id
    conversation_remaining=60.0
    # Announce the conversation before the player starts typing.
    if is_instance_valid(http) and http.get_http_client_status()!=HTTPClient.STATUS_DISCONNECTED:http.cancel_request()
    elapsed=1.0

func end_conversation() -> void:
    if not conversation_id.is_empty():elapsed=1.0
    conversation_id=""
    conversation_remaining=0.0

func speak(id: String,message: String,pos: Vector2) -> void:
    dialogue_speaker=""
    dialogue_speech=""
    if _action("speak",{"id":id,"message":message,"language":"it" if preload("res://scripts/GeoLanguage.gd").italian() else "en","x":pos.x,"z":pos.y}):
        speech_request=true
        speaking_remaining=0.0
        conversation_remaining=SPEECH_TIMEOUT+5.0
        last_message="Waiting for reply / In attesa di risposta..."
    else:
        end_conversation()
        last_message="Conversation unavailable; try again / Riprova."
        dialogue_reply.emit(last_message,false,false)

func drive_command(command: String,pos: Vector2,turn: int=0) -> void:
    if action_pending or (not connected and command!="status"):return
    if drive_needs_status and command!="status":return
    driving_request=true
    _action("drive",{"command":command,"x":pos.x,"z":pos.y,"turn":turn})
    if not action_pending:driving_request=false

func perform(id: String,pos: Vector2) -> bool:
    if id=="custody-fast-forward-stop":
        if custody_fast_forward:
            _stop_custody_fast_forward("user")
            last_message=preload("res://scripts/GeoLanguage.gd").choose("Fast-forward stopped after the current batch.","Avanzamento rapido interrotto dopo il blocco corrente.")
        return true
    if id=="custody-fast-forward":
        if custody_fast_forward:return true
        if not bool(world.get("confined",false)) or not connected:return false
        end_conversation()
        custody_fast_forward=true
        custody_retry_count=0
        custody_retry_after_msec=0
        custody_start_remaining=int(world.get("justice",{}).get("minutesRemaining",0))
        print("Custody fast-forward: enabled, remaining=",custody_start_remaining)
        # Let the normal update loop submit the batch when both requests are idle.
        return true
    return _action("action",{"id":id,"x":pos.x,"z":pos.y})

func _action(endpoint: String,data: Dictionary) -> bool:
    var lang=preload("res://scripts/GeoLanguage.gd")
    if custody_fast_forward and str(data.get("id",""))!="custody-fast-forward":
        last_message=lang.choose("Stop fast-forward first.","Interrompi prima l’avanzamento rapido.")
        return false
    if not connected and not (endpoint=="drive" and str(data.get("command",""))=="status"):
        last_message=lang.choose("Server reconnecting; try again.","Riconnessione al server; riprova.")
        return false
    if action_pending or action_http.get_http_client_status()!=HTTPClient.STATUS_DISCONNECTED:
        if endpoint!="drive":last_message=lang.choose("An activity is still running.","Un’attività è ancora in corso.")
        return false
    if awaiting_home_snapshot and endpoint!="drive":
        last_message=lang.choose("Updating activities...","Aggiornamento attività...")
        return false
    # Discard any in-flight pre-action snapshot; refresh after the server responds.
    if endpoint!="drive" and http.get_http_client_status()!=HTTPClient.STATUS_DISCONNECTED:http.cancel_request()
    # Long childhood batches still simulate every minute; do not abandon a
    # running request after the ordinary interaction timeout.
    # Ollama itself can use 45 seconds, plus server simulation and persistence.
    var custody_action:=str(data.get("id","")).begins_with("custody-")
    action_http.timeout=180.0 if custody_action else (0.0 if str(data.get("id","")) in ["rebirth-wait","rebirth-wait-fast","rebirth-wait-extended"] else (SPEECH_TIMEOUT if endpoint=="speak" else 30.0))
    action_pending=action_http.request("http://127.0.0.1:8091/geo/"+endpoint,["Content-Type: application/json"],HTTPClient.METHOD_POST,JSON.stringify(data))==OK
    if action_pending:
        action_started_msec=Time.get_ticks_msec()
        pending_action_label=endpoint if endpoint=="speak" else endpoint+":"+str(data.get("id",data.get("command","")))
        if pending_action_label.begins_with("action:rebirth-wait"):print("Birth wait: request started ",pending_action_label)
        if custody_action:
            print("Custody action started: ",pending_action_label," day=",day," minute=",minute)
            last_message=lang.choose("Activity in progress…","Attività in corso…")
    else:
        last_message=lang.choose("Request could not start; try again.","Richiesta non avviata; riprova.")
        if custody_action:push_warning("Custody action could not start: "+str(data.get("id","")))
    if action_pending and str(data.get("id","")).begins_with("rebirth-wait"):
        last_message=lang.choose("Simulating the city…","Simulazione della città…")
    return action_pending

func _action_received(result: int,code: int,_headers: PackedStringArray,body: PackedByteArray) -> void:
    action_pending=false
    var was_speech:=speech_request
    var was_driving:=driving_request
    speech_request=false
    var parsed:=HttpReply.decode(body)
    if driving_request:
        driving_request=false
        var request_ms:=Time.get_ticks_msec()-action_started_msec
        if request_ms>=200 or result!=HTTPRequest.RESULT_SUCCESS or code!=200:
            print("Drive HTTP: ",pending_action_label," elapsed_ms=",request_ms," status=",code," result=",result)
        if result==HTTPRequest.RESULT_SUCCESS and code==200 and parsed.has("active"):
            drive_needs_status=false
            connected=true
            driving=parsed
            drive_pose.emit(parsed)
        elif bool(world.get("confined",false)):
            drive_needs_status=false
            driving.clear()
        else:
            drive_needs_status=true
            elapsed=2.0
    if result==HTTPRequest.RESULT_SUCCESS and code==200 and parsed is Dictionary and parsed.get("arrival") is Dictionary:
        var arrival: Dictionary=parsed["arrival"]
        first_snapshot.emit(Vector2(float(arrival["x"]),float(arrival["z"])))
    var response_message:=HttpReply.describe(result,code,parsed)
    if pending_action_label.begins_with("action:custody-"):
        print("Custody action finished: ",pending_action_label," status=",code," elapsed_ms=",Time.get_ticks_msec()-action_started_msec," message=",response_message)
    if pending_action_label.begins_with("action:rebirth-wait"):
        print("Birth wait: request finished status=",code," elapsed_ms=",Time.get_ticks_msec()-action_started_msec," message=",response_message)
    if not response_message.is_empty():last_message=response_message
    if result!=HTTPRequest.RESULT_SUCCESS or code!=200 or parsed.is_empty():
        var reason:=response_message.replace("\n"," ").replace("\r"," ").left(240)
        push_warning("Geographic HTTP action %s: result=%d status=%d body_bytes=%d reason=%s" % [pending_action_label,result,code,body.size(),reason])
    if result==HTTPRequest.RESULT_SUCCESS and code==200 and not parsed.is_empty() and pending_action_label.begins_with("action:rebirth-home-"):
        home_action_completed.emit(pending_action_label.trim_prefix("action:rebirth-home-"))
    elif result==HTTPRequest.RESULT_SUCCESS and code==200 and not parsed.is_empty() and pending_action_label.begins_with("action:local-grocery-cook-"):
        home_action_completed.emit(pending_action_label.trim_prefix("action:"))
    var fast_batch:=pending_action_label=="action:custody-fast-forward"
    if fast_batch and custody_fast_forward:
        if result==HTTPRequest.RESULT_SUCCESS and code==200 and not parsed.is_empty():
            custody_retry_count=0
            custody_retry_after_msec=0
        elif result==HTTPRequest.RESULT_SUCCESS and code>=400 and code<500:
            _stop_custody_fast_forward("server rejected: "+response_message)
        else:
            # The server may have committed the batch even if its response was lost.
            # Reconcile through a new snapshot before sending anything else.
            custody_retry_count+=1
            custody_retry_after_msec=Time.get_ticks_msec()+2000
            print("Custody fast-forward: uncertain response, refreshing snapshot, retries=",custody_retry_count)
            if custody_retry_count>=3:
                _stop_custody_fast_forward("three unsuccessful responses")
    awaiting_home_snapshot=fast_batch or pending_action_label.begins_with("action:rebirth-") or pending_action_label=="action:rebirth-wake" or pending_action_label.begins_with("enter:")
    pending_action_label=""
    if was_speech:
        var ok:=result==HTTPRequest.RESULT_SUCCESS and code==200 and not str(parsed.get("message","")).is_empty()
        if ok and not conversation_id.is_empty():
            speaking_id=conversation_id
            speaking_remaining=clampf(float(last_message.length())/18.0,1.0,10.0)
            conversation_remaining=60.0
        elif not ok:
            # A timeout is not an NPC refusal. Allow another attempt if still nearby.
            if (result==HTTPRequest.RESULT_TIMEOUT or code==503) and not conversation_id.is_empty():conversation_remaining=60.0
            else:end_conversation()
        var ended:=bool(parsed.get("ended",false))
        if ended:end_conversation()
        dialogue_speaker=str(parsed["speaker"]) if parsed.get("speaker") is String else ""
        dialogue_speech=str(parsed["speech"]) if parsed.get("speech") is String else ""
        dialogue_reply.emit(last_message,ok,ended)
    if not was_driving or not bool(driving.get("active",false)):elapsed=1.0

func _stop_custody_fast_forward(reason: String) -> void:
    if custody_fast_forward:print("Custody fast-forward: stopped: ",reason)
    custody_fast_forward=false

func _offline() -> void:
    if custody_fast_forward:
        awaiting_home_snapshot=true
        print("Custody fast-forward: paused until server reconnects")
    connected=false
    remark_time=0
    if is_instance_valid(remark_label):remark_label.hide()
    # Retain the last authoritative life/room state during a transient failure.
    # Do not unlock custody or childhood restrictions or erase nearby actors.
    traffic.set_java_population(enabled)

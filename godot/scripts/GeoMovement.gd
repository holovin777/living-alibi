extends RefCounted
const Lang=preload("res://scripts/GeoLanguage.gd")
## UI restrictions and authoritative life rules are distinct from network errors.
static func block_reason(map_open: bool,chat_open: bool,actions_open: bool,phone_open: bool,shared: bool,has_snapshot: bool,world: Dictionary,room_id: String="") -> String:
    if map_open:return "Map open / Mappa aperta · M or Esc"
    if chat_open:return "Chat open / Chat aperta · Esc"
    if actions_open:return Lang.choose("Actions open · Esc","Azioni aperte · Esc")
    if phone_open:return "Phone open / Telefono aperto · P or Esc"
    if not shared:return ""
    if not has_snapshot:return "Waiting for world / Attesa del mondo..."
    if bool(world.get("confined",false)):
        # Only the actual, enclosed custody interior permits local movement.
        var interior=world.get("interior")
        if room_id in ["CUSTODY","PRISON_CELL","PRISON_YARD"] and interior is Dictionary and str(interior.get("id",""))==room_id:return ""
        return "In custody / In custodia · F: actions"
    if str(world.get("pedestrianEmergencyStatus","NONE"))=="WAITING":return "Waiting for ambulance / Attesa ambulanza"
    if str(world.get("pedestrianEmergencyStatus","NONE"))=="TRANSPORTING":return "Ambulance transport / Trasporto in ambulanza"
    if bool(world.get("rebirth",false)):
        var life: Dictionary=world.get("life",{})
        if str(life.get("phase",""))=="CHOICE":return Lang.choose("Awaiting next life · F: continue","In attesa della prossima vita · F: continua")
        if str(life.get("phase",""))=="CHILDHOOD" and int(life.get("age",0))<6:return Lang.choose("Early childhood · F: skip to age six","Prima infanzia · F: passa a sei anni")
        if not bool(life.get("canWalk",false)):
            for action in world.get("actions",[]):
                if str(action.get("id",""))=="rebirth-wake":return Lang.choose("Sleeping · Space or WASD: wake up","Dormi · Spazio o WASD: svegliati")
            return Lang.choose("Walking unavailable · age %s · F: activities","Movimento non disponibile · età %s · F: attività") % life.get("age",0)
    return ""

static func outside_limit(life: Dictionary,center: Vector2,current: Vector2,predicted: Vector2) -> bool:
    var radius:=float(life.get("radius",24))
    if radius<=0.0 or str(life.get("phase",""))=="LINKED_ADULT":return false
    return predicted.distance_to(center)>radius and predicted.distance_to(center)>current.distance_to(center)

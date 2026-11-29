extends SceneTree
func _initialize() -> void:
    call_deferred("_check")
func _check() -> void:
    var hud=preload("res://scripts/GeoHUD.gd").new()
    root.add_child(hud)
    hud.refresh({"health":96,"hunger":46,"thirst":64,"fatigue":32,"hygiene":80},"Centro","T: talk","",true)
    if hud.bars["health"].value!=96 or hud.bars["thirst"].value!=36 or hud.bars["hunger"].value!=54 or hud.bars["fatigue"].value!=68:
        push_error("HUD does not reflect Java values");quit(1);return
    hud.refresh({"thirst":0,"hunger":0,"fatigue":0},"Centro","","",true)
    if hud.bars["thirst"].value!=100 or hud.bars["hunger"].value!=100 or hud.bars["fatigue"].value!=100:
        push_error("Full satisfaction must display 100 percent");quit(1);return
    hud.refresh({"health":0,"alive":false,"life":{"phase":"CHOICE"}},"Centro","","",true)
    if hud.values["health"].text!="—" or hud.time_label.text.contains("null"):
        push_error("Unborn life should not show a dead health bar");quit(1);return
    hud.refresh({"health":0,"alive":false,"life":{"phase":"LINKED_ADULT"}},"Centro","","",true)
    if hud.values["health"].text!="0%":
        push_error("Actual zero health must not be hidden");quit(1);return
    var lang=preload("res://scripts/GeoLanguage.gd")
    lang.Settings.select_locale("it",false)
    hud.refresh({"thirst":0},"Police custody / Custodia","","",true)
    if hud.names["thirst"].text!="Idratazione" or hud.title_label.text!="Custodia" or lang.custody_action("custody-water","")!="Bevi · 2 min":
        push_error("Italian HUD and custody localization failed");quit(1);return
    if not lang.yard_hint("PRISON",[{"id":"custody-yard-enter"}],540).contains("E: esci"):
        push_error("Open yard hint missing");quit(1);return
    if not lang.yard_hint("PRISON",[{"id":"custody-yard-wait"}],720).contains("15:00"):
        push_error("Afternoon recreation hint missing");quit(1);return
    if not lang.yard_hint("PRISON",[{"id":"custody-yard-wait"}],1020).contains("09:00"):
        push_error("Next morning recreation hint missing");quit(1);return
    if not lang.yard_hint("DETAINED",[],540).contains("non disponibile"):
        push_error("Detention must not advertise yard access");quit(1);return
    if not lang.yard_hint("PRISON",[{"id":"custody-yard-return"}],540).contains("torna in cella"):
        push_error("Yard exit hint missing");quit(1);return
    lang.Settings.select_locale("en",false)
    var chat=preload("res://scripts/GeoDialogue.gd").new()
    root.add_child(chat)
    var voice_a: Dictionary=chat.voice_profile("Andrea",3)
    if voice_a!=chat.voice_profile("Andrea",3) or int(voice_a["index"])<0 or int(voice_a["index"])>=3:
        push_error("NPC voice profile is not stable");quit(1);return
    var tattoo=preload("res://scripts/GeoTattooPreview.gd").new()
    root.add_child(tattoo)
    if tattoo.design_id("Broken chain / Catena spezzata")!="BROKEN_CHAIN":
        push_error("Saved tattoo cannot be previewed");quit(1);return
    var body=preload("res://scripts/GeoBodyView.gd").new()
    root.add_child(body)
    body.sync([{"name":"Broken chain / Catena spezzata"},{"name":"Star / Stella"}])
    if body.get_child_count()!=4:
        push_error("First-person tattoo decals missing");quit(1);return
    body.sync([])
    if body.get_child_count()!=2:
        push_error("Old body decals survived reset");quit(1);return
    tattoo.configure("BROKEN_CHAIN")
    if tattoo.design!="BROKEN_CHAIN" or tattoo.custom_minimum_size.x<100:
        push_error("Tattoo preview not configured");quit(1);return
    chat.open_for("one")
    chat.set_waiting(true)
    chat._process(5.0)
    if chat.input.editable or not chat.send_button.disabled or not chat.status.text.contains("Thinking") or not chat.status.text.contains("5s"):
        push_error("Dialogue waiting feedback missing");quit(1);return
    chat._process(12.0)
    if not chat.status.text.contains("17s") or not chat.status.text.contains("Still waiting"):
        push_error("Long dialogue wait feedback missing");quit(1);return
    chat.set_waiting(false)
    if not chat.input.editable or chat.send_button.disabled or chat.is_processing():
        push_error("Dialogue waiting did not reset");quit(1);return
    chat.set_waiting(true)
    chat.hide()
    if chat.waiting_for_reply or chat.is_processing():
        push_error("Hidden dialogue kept waiting animation active");quit(1);return
    chat.open_for("one")
    chat.add_line("Hello")
    chat.reply("Ciao",true,"Unknown officer","Ciao")
    chat.reply("Mi chiamo Andrea.",true,"Andrea","Mi chiamo Andrea.")
    if chat.title.text!="Andrea":
        push_error("Introduced name not displayed");quit(1);return
    chat.open_for("two")
    if chat.title.text=="Andrea":
        push_error("NPC name leaked between conversations");quit(1);return
    if not chat.log_view.text.is_empty():
        push_error("Conversation leaked between NPCs");quit(1);return
    chat.open_for("one")
    if chat.title.text!="Andrea":
        push_error("Introduced name forgotten on reopening chat");quit(1);return
    if not chat.log_view.text.contains("Ciao"):
        push_error("Conversation history missing");quit(1);return
    var traffic=preload("res://scripts/GeoTraffic.gd").new()
    root.add_child(traffic)
    var person=traffic._person({},"test")
    traffic.add_child(person)
    if not person.has_node("Mouth") or not person.has_node("LegL") or not person.has_node("ArmR"):
        push_error("Character animation nodes missing");quit(1);return
    var reply=preload("res://scripts/GeoHttpReply.gd")
    if not reply.decode(PackedByteArray()).is_empty() or not reply.decode("<html>error</html>".to_utf8_buffer()).is_empty():
        push_error("Invalid HTTP body accepted");quit(1);return
    var parsed: Dictionary=reply.decode('{"message":"Ciao"}'.to_utf8_buffer())
    if reply.describe(HTTPRequest.RESULT_SUCCESS,200,parsed)!="Ciao" or not reply.describe(HTTPRequest.RESULT_TIMEOUT,0,{}).contains("timed out"):
        push_error("HTTP dialogue diagnostic failed");quit(1);return
    if not reply.describe(HTTPRequest.RESULT_SUCCESS,200,{"active":true,"message":""}).is_empty():
        push_error("Normal driving response shown as error");quit(1);return
    print("GeoHudDialogueSmoke: ALL CHECKS PASSED")
    quit(0)

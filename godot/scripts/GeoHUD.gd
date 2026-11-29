extends Control
const Lang=preload("res://scripts/GeoLanguage.gd")
var names: Dictionary={}
var title_label: Label
var time_label: Label
var hint_label: Label
var message_label: Label
var bars: Dictionary={}
var values: Dictionary={}
var fps_label: Label
var metrics=[["health","Health","Salute","#79bd91",false],["hunger","Satiety","Sazietà","#d9aa61",true],["thirst","Hydration","Idratazione","#78bbd9",true],["fatigue","Energy","Energia","#ad9ad5",true],["hygiene","Hygiene","Igiene","#9abcb1",false]]

func _ready() -> void:
    mouse_filter=Control.MOUSE_FILTER_IGNORE
    set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    var panel:=PanelContainer.new()
    panel.position=Vector2(16,16)
    panel.mouse_filter=Control.MOUSE_FILTER_IGNORE
    panel.custom_minimum_size.x=278
    panel.add_theme_stylebox_override("panel",style())
    add_child(panel)
    var column:=VBoxContainer.new()
    column.mouse_filter=Control.MOUSE_FILTER_IGNORE
    column.add_theme_constant_override("separation",5)
    panel.add_child(column)
    title_label=Label.new()
    title_label.add_theme_font_size_override("font_size",19)
    column.add_child(title_label)
    time_label=Label.new()
    time_label.modulate=Color("#d1d9dd")
    column.add_child(time_label)
    column.add_child(HSeparator.new())
    for metric in metrics:
        var key: String=metric[0]
        var row:=HBoxContainer.new()
        column.add_child(row)
        var name_label:=Label.new()
        name_label.text=Lang.choose(metric[1],metric[2])
        names[key]=name_label
        name_label.size_flags_horizontal=Control.SIZE_EXPAND_FILL
        row.add_child(name_label)
        var value:=Label.new()
        row.add_child(value)
        values[key]=value
        var bar:=ProgressBar.new()
        bar.max_value=100
        bar.show_percentage=false
        bar.custom_minimum_size.y=7
        var fill:=StyleBoxFlat.new()
        fill.bg_color=Color(metric[3])
        fill.set_corner_radius_all(3)
        var bg:=StyleBoxFlat.new()
        bg.bg_color=Color("#34414a")
        bg.set_corner_radius_all(3)
        bar.add_theme_stylebox_override("fill",fill)
        bar.add_theme_stylebox_override("background",bg)
        column.add_child(bar)
        bars[key]=bar
    var bottom:=VBoxContainer.new()
    bottom.set_anchors_and_offsets_preset(Control.PRESET_CENTER_BOTTOM)
    bottom.offset_left=-330
    bottom.offset_right=330
    bottom.offset_top=-125
    bottom.offset_bottom=-35
    bottom.mouse_filter=Control.MOUSE_FILTER_IGNORE
    add_child(bottom)
    message_label=Label.new()
    message_label.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
    message_label.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    message_label.add_theme_color_override("font_shadow_color",Color.BLACK)
    message_label.add_theme_constant_override("shadow_offset_x",1)
    message_label.add_theme_constant_override("shadow_offset_y",2)
    bottom.add_child(message_label)
    var hints:=PanelContainer.new()
    hints.mouse_filter=Control.MOUSE_FILTER_IGNORE
    hints.add_theme_stylebox_override("panel",style())
    bottom.add_child(hints)
    hint_label=Label.new()
    hint_label.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
    hint_label.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    hints.add_child(hint_label)
    fps_label=Label.new()
    fps_label.set_anchors_and_offsets_preset(Control.PRESET_TOP_RIGHT)
    fps_label.offset_left=-110
    fps_label.offset_right=-14
    fps_label.offset_top=12
    fps_label.horizontal_alignment=HORIZONTAL_ALIGNMENT_RIGHT
    add_child(fps_label)
    refresh({}, "Vigevano", "", "", false)

static func style() -> StyleBoxFlat:
    var s:=StyleBoxFlat.new()
    s.bg_color=Color(0.035,0.065,0.085,0.91)
    s.set_corner_radius_all(9)
    s.content_margin_left=14
    s.content_margin_right=14
    s.content_margin_top=10
    s.content_margin_bottom=10
    return s

func refresh(world: Dictionary, location: String, hint: String, message: String, connected: bool) -> void:
    var life: Dictionary=world.get("life",{}) if world.get("life") is Dictionary else {}
    title_label.text=Lang.pair(location) if not location.is_empty() else "Vigevano"
    var minute:=int(world.get("minute",0))
    var person_name: String=str(life["name"]) if life.get("name") is String and not str(life["name"]).is_empty() else Lang.choose("Character","Personaggio")
    if str(life.get("phase",""))=="CHOICE":
        person_name=Lang.choose("Awaiting a new life","In attesa di una nuova vita")
    time_label.text="%s  ·  %02d:%02d  ·  €%s" % [person_name,int(minute/60),minute%60,"—" if str(life.get("phase",""))=="CHOICE" else world.get("money","—")] if connected else Lang.choose("Connecting...","Connessione...")
    for metric in metrics:
        var key: String=metric[0]
        var known: bool=world.has(key) and str(life.get("phase",""))!="CHOICE"
        names[key].text=Lang.choose(metric[1],metric[2])
        var raw:=clampf(float(world.get(key,0)),0,100)
        var value:=100.0-raw if metric[4] else raw
        bars[key].value=value if known else 0.0
        values[key].text="%d%%" % roundi(value) if known else "—"
        var critical: bool=known and value<=25
        values[key].modulate=Color("#ff9d85") if critical else Color.WHITE
    var controls: String=Lang.choose("WASD · F Actions · I Character · Esc Menu","WASD · F Azioni · I Personaggio · Esc Menu") if bool(world.get("confined",false)) else Lang.choose("WASD · Space · M Map · P Phone · F Actions · I Character · Esc Menu","WASD · Spazio · M Mappa · P Telefono · F Azioni · I Personaggio · Esc Menu")
    if connected and str(life.get("phase",""))=="CHOICE":
        hint_label.text=Lang.choose("No active life · F: life choices","Nessuna vita attiva · F: scelta della vita")+"\n"+controls
    else:
        hint_label.text=hint+"\n"+controls
    var localized:=message
    for pair in [["Drank tap water","Hai bevuto acqua dal rubinetto"],["Took a shower","Hai fatto la doccia"],["Used the toilet","Hai usato il WC"],["Relaxed watching television","Ti sei rilassato guardando la TV"]]:
        localized=localized.replace(pair[0]+" / "+pair[1],Lang.choose(pair[0],pair[1]))
    message_label.text=Lang.custody_message(localized) if bool(world.get("confined",false)) else localized
    fps_label.text="%d FPS" % Engine.get_frames_per_second()

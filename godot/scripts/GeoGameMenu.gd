extends Control
## Local overlay; the persistent world and residents keep running.
signal requested(action: String)
signal language_changed
const Lang=preload("res://scripts/GeoLanguage.gd")
var localized: Dictionary={}
func _label(node: Control,en: String,it: String) -> void:
    localized[node]=[en,it]
    node.text=Lang.choose(en,it)
func _change_language(index: int) -> void:
    Lang.Settings.select_locale("it" if index==1 else "en")
    for node in localized:
        var words: Array=localized[node]
        node.text=Lang.choose(words[0],words[1])
    language_changed.emit()
var volume: HSlider
var subtitle: Label
const SETTINGS="user://geo-settings.cfg"

func _ready() -> void:
    set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    var shade:=ColorRect.new()
    shade.color=Color(0.025,0.045,0.06,0.87)
    shade.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    add_child(shade)
    var center:=CenterContainer.new()
    center.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    add_child(center)
    var panel:=PanelContainer.new()
    panel.custom_minimum_size=Vector2(380,0)
    var style:=StyleBoxFlat.new()
    style.bg_color=Color("#17272f")
    style.border_color=Color("#50616a")
    style.set_border_width_all(1)
    style.set_corner_radius_all(12)
    style.content_margin_left=24
    style.content_margin_right=24
    style.content_margin_top=22
    style.content_margin_bottom=22
    panel.add_theme_stylebox_override("panel",style)
    center.add_child(panel)
    var content:=VBoxContainer.new()
    content.add_theme_constant_override("separation",10)
    panel.add_child(content)
    var title:=Label.new()
    title.text="LIVING ALIBI"
    title.add_theme_font_size_override("font_size",30)
    title.modulate=Color("#f1d8a2")
    content.add_child(title)
    subtitle=Label.new()
    _label(subtitle,"Vigevano · Your life","Vigevano · La tua vita")
    content.add_child(subtitle)
    content.add_child(HSeparator.new())
    for item in [["resume","Continue / Continua"],["map","City map / Mappa"],["identity","Character / Personaggio"],["actions","Actions / Azioni"],["phone","Phone / Telefono"]]:
        var b:=Button.new()
        b.name=item[0].capitalize()
        var parts: PackedStringArray=str(item[1]).split(" / ")
        _label(b,parts[0],parts[1])
        b.custom_minimum_size.y=38
        b.pressed.connect(_choose.bind(str(item[0])))
        content.add_child(b)
    content.add_child(HSeparator.new())
    var label:=Label.new()
    _label(label,"Sound volume","Volume audio")
    content.add_child(label)
    volume=HSlider.new()
    volume.min_value=0
    volume.max_value=100
    volume.step=5
    var cfg:=ConfigFile.new()
    cfg.load(SETTINGS)
    volume.value=clampf(float(cfg.get_value("audio","master",100)),0,100)
    content.add_child(volume)
    _set_volume(volume.value,false)
    volume.value_changed.connect(func(value: float):_set_volume(value,true))
    var language_label:=Label.new()
    _label(language_label,"Language","Lingua")
    content.add_child(language_label)
    var language:=OptionButton.new()
    language.add_item("English")
    language.add_item("Italiano")
    language.select(1 if Lang.italian() else 0)
    language.item_selected.connect(_change_language)
    content.add_child(language)
    var exit:=Button.new()
    _label(exit,"Exit game","Esci dal gioco")
    exit.custom_minimum_size.y=38
    exit.pressed.connect(_choose.bind("quit"))
    content.add_child(exit)
    var note:=Label.new()
    _label(note,"Esc: close · The world keeps living.","Esc: chiudi · Il mondo continua a vivere.")
    note.add_theme_font_size_override("font_size",13)
    note.modulate=Color("#a8b9c0")
    content.add_child(note)
    hide()

func _choose(action: String) -> void:
    requested.emit(action)

func _set_volume(value: float, persist: bool) -> void:
    var index:=AudioServer.get_bus_index("Master")
    if index>=0:
        AudioServer.set_bus_mute(index,value<=0)
        AudioServer.set_bus_volume_db(index,linear_to_db(maxf(value/100.0,0.001)))
    if persist:
        var cfg:=ConfigFile.new()
        cfg.load(SETTINGS)
        cfg.set_value("audio","master",value)
        cfg.save(SETTINGS)

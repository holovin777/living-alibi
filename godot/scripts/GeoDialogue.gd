extends PanelContainer
signal text_submitted(message: String)
signal closed
var input: LineEdit
var log_view: RichTextLabel
var status: Label
var send_button: Button
var voice: CheckButton
var voice_id: String=""
var history: Dictionary={}
var speaker_labels: Dictionary={}
var target: String=""
var title: Label
var waiting_for_reply:=false
var waiting_elapsed:=0.0
const Lang=preload("res://scripts/GeoLanguage.gd")

func _ready() -> void:
    add_theme_stylebox_override("panel",preload("res://scripts/GeoHUD.gd").style())
    set_anchors_and_offsets_preset(Control.PRESET_CENTER_BOTTOM)
    offset_left=-320
    offset_right=320
    offset_top=-390
    offset_bottom=-135
    var col:=VBoxContainer.new()
    col.add_theme_constant_override("separation",8)
    add_child(col)
    var header:=HBoxContainer.new()
    col.add_child(header)
    title=Label.new()
    title.text="Conversation / Conversazione"
    title.add_theme_font_size_override("font_size",20)
    title.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    header.add_child(title)
    var close:=Button.new()
    close.text="Esc"
    close.pressed.connect(func():closed.emit())
    header.add_child(close)
    log_view=RichTextLabel.new()
    log_view.bbcode_enabled=false
    log_view.scroll_following=true
    log_view.custom_minimum_size.y=125
    log_view.size_flags_vertical=Control.SIZE_EXPAND_FILL
    col.add_child(log_view)
    status=Label.new()
    col.add_child(status)
    var row:=HBoxContainer.new()
    col.add_child(row)
    input=LineEdit.new()
    input.placeholder_text=Lang.choose("Write a message","Scrivi un messaggio")
    input.max_length=400
    input.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    input.text_submitted.connect(_submit)
    row.add_child(input)
    send_button=Button.new()
    send_button.text=Lang.choose("Send","Invia")
    send_button.pressed.connect(func():_submit(input.text))
    row.add_child(send_button)
    voice=CheckButton.new()
    voice.text=Lang.choose("NPC voice (system TTS)","Voce NPC (sintesi vocale)")
    voice.button_pressed=false
    col.add_child(voice)
    hide()
    visibility_changed.connect(func():
        if not visible and waiting_for_reply:set_waiting(false))
    set_process(false)

func _process(delta: float) -> void:
    if not waiting_for_reply:return
    waiting_elapsed+=delta
    _render_waiting()

func _render_waiting() -> void:
    var seconds:=int(waiting_elapsed)
    var dots:=".".repeat(1+posmod(int(waiting_elapsed*2.0),3))
    var hint:=Lang.choose("Listening","Ti ascolta") if seconds<3 else Lang.choose("Thinking","Sta pensando")
    if seconds>=15:hint=Lang.choose("Still waiting for a reply","Ancora in attesa della risposta")
    status.text="%s%s  %ds · Esc" % [hint,dots,seconds]

func open_for(id: String) -> void:
    target=id
    title.text=str(speaker_labels.get(id,Lang.choose("Unknown person","Persona sconosciuta")))
    if not history.has(id):
        if history.size()>=32:
            var oldest=history.keys()[0]
            history.erase(oldest)
            speaker_labels.erase(oldest)
        history[id]=[]
    _render()
    input.clear()
    set_waiting(false)
    show()
    input.grab_focus()

func _render() -> void:
    log_view.text="\n\n".join(history.get(target,[]))

func add_line(line: String) -> void:
    if target.is_empty():return
    var lines: Array=history.get(target,[])
    lines.append(line)
    if lines.size()>24:lines.pop_front()
    history[target]=lines
    _render()

func set_waiting(waiting: bool) -> void:
    waiting_for_reply=waiting
    waiting_elapsed=0.0
    set_process(waiting)
    input.editable=not waiting
    send_button.disabled=waiting
    if waiting:_render_waiting()
    else:status.text=Lang.choose("Enter: send · Esc: leave","Invio: manda · Esc: chiudi")

func _submit(message: String) -> void:
    if not input.editable or message.strip_edges().is_empty():return
    text_submitted.emit(message.strip_edges())

func reply(message: String, ok: bool,speaker: String="",speech: String="") -> void:
    var words:=speech if not speech.is_empty() else message
    if ok and not speaker.is_empty():
        title.text=speaker
        speaker_labels[target]=speaker
    elif ok:
        var separator:=message.find(": ")
        if separator>0 and separator<60 and not message.substr(0,separator).contains("\n"):
            title.text=message.substr(0,separator)
            words=message.substr(separator+2)
    add_line(words if ok else Lang.choose("[System] ","[Sistema] ")+message)
    set_waiting(false)
    input.grab_focus()
    if ok and voice.button_pressed:
        var voices:=DisplayServer.tts_get_voices_for_language("it" if Lang.italian() else "en")
        if not voices.is_empty():
            voices.sort()
            var profile:=voice_profile(target,voices.size())
            voice_id=str(voices[int(profile["index"])])
            DisplayServer.tts_speak(words,voice_id,75,float(profile["pitch"]),float(profile["rate"]),0,true)
        else:
            status.text=Lang.choose("No system voice for this language","Voce di sistema non disponibile per questa lingua")

# Stable variation by resident ID, even when only one system voice is installed.
static func voice_profile(id: String,count: int) -> Dictionary:
    var seed_value:=id.hash()
    return {"index":posmod(seed_value,maxi(1,count)),"pitch":0.82+float(posmod(seed_value,19))*0.02,"rate":0.86+float(posmod(("rate:"+id).hash(),15))*0.02}

func finish(reason: String) -> void:
    set_waiting(false)
    status.text=reason
    input.editable=false
    send_button.disabled=true

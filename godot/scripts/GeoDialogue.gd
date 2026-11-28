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
var target: String=""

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
    var title:=Label.new()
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
    input.placeholder_text="Scrivi / Write a message"
    input.max_length=400
    input.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    input.text_submitted.connect(_submit)
    row.add_child(input)
    send_button=Button.new()
    send_button.text="Send / Invia"
    send_button.pressed.connect(func():_submit(input.text))
    row.add_child(send_button)
    voice=CheckButton.new()
    voice.text="NPC voice / Voce (system TTS)"
    voice.button_pressed=false
    col.add_child(voice)
    hide()

func open_for(id: String) -> void:
    target=id
    if not history.has(id):
        if history.size()>=32:history.erase(history.keys()[0])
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
    input.editable=not waiting
    send_button.disabled=waiting
    status.text="Waiting for reply / Attendi..." if waiting else "Enter: send · Esc: leave"

func _submit(message: String) -> void:
    if not input.editable or message.strip_edges().is_empty():return
    text_submitted.emit(message.strip_edges())

func reply(message: String, ok: bool) -> void:
    add_line(message)
    set_waiting(false)
    input.grab_focus()
    if ok and voice.button_pressed:
        if voice_id.is_empty():
            var voices:=DisplayServer.tts_get_voices_for_language("it")
            if not voices.is_empty():voice_id=str(voices[0])
        if not voice_id.is_empty():
            DisplayServer.tts_speak(message,voice_id,75,1.0,1.0,0,true)
        else:status.text="No Italian system voice / Voce italiana non disponibile"

func finish(reason: String) -> void:
    status.text=reason
    input.editable=false
    send_button.disabled=true

extends RefCounted
const Settings=preload("res://scripts/GameLanguage.gd")

static func italian() -> bool:
    return TranslationServer.get_locale().begins_with("it")

static func choose(en: String,it: String) -> String:
    return it if italian() else en

# Only use for known bilingual labels, not arbitrary NPC speech or names.
static func pair(value: String) -> String:
    var parts:=value.split(" / ",true)
    if parts.size()!=2:return value
    var left:=parts[0]
    var right:=parts[1]
    if left.begins_with("Piccolini · "):return choose(left,"Piccolini · "+right)
    if left.contains(" · ") or left.contains(" → ") or left.contains("\n"):return value
    var tail:=right.find(" · ")
    if tail>=0:
        return choose(left,right.substr(0,tail))+right.substr(tail)
    return choose(left,right)

static func status(value: String) -> String:
    match value:
        "PRISON":return choose("Prison","Carcere")
        "DETAINED","CUSTODY":return choose("Detained","In custodia")
        "RELEASED":return choose("Released","Rilasciato")
    return value

# The server's action list is authoritative; the clock only explains the next period.
static func yard_hint(stage: String,actions: Array,minute: int) -> String:
    var ids: Array=[]
    for action in actions:
        ids.append(str(action.get("id","")))
    if "custody-yard-return" in ids:return choose("E: return to cell","E: torna in cella")
    if "custody-yard-enter" in ids:return choose("Yard open · E: go outside","Cortile aperto · E: esci")
    if stage!="PRISON":return choose("Detention · no outdoor recreation","Custodia · ora d’aria non disponibile")
    if "custody-yard-wait" in ids:
        var next_hour:="15:00" if minute>=660 and minute<900 else "09:00"
        return choose("Yard opens at ","Cortile apre alle ")+next_hour+choose(" · F: wait"," · F: attendi")
    return choose("Yard unavailable · F: activities","Cortile non disponibile · F: attività")

static func custody_action(id: String,label: String) -> String:
    match id:
        "custody-meal":return choose("Eat a meal","Mangia")+" · 15 min"
        "custody-water":return choose("Drink water","Bevi")+" · 2 min"
        "custody-wash":return choose("Wash at the sink","Lavati al lavandino")+" · 5 min"
        "custody-rest":return choose("Rest on the bed","Riposa sul letto")+" · 30 min"
        "custody-read":return choose("Read a book","Leggi un libro")+" · 20 min"
        "custody-exercise":return choose("Exercise","Fai esercizi")+" · 10 min"
        "custody-reason":return choose("Ask why you are detained","Chiedi il motivo della custodia")
        "custody-question":return choose("Ask about release","Chiedi quando esci")
        "custody-fast-forward":return choose("Fast-forward until release","Avanza fino alla liberazione")
        "custody-wait":return choose("Wait 15 minutes","Attendi 15 minuti")
        "custody-yard-enter":return choose("Go to exercise yard","Esci in cortile")
        "custody-yard-return":return choose("Return to cell","Torna in cella")
        "custody-yard-wait":return choose("Wait toward outdoor recreation (max 30 min)","Attendi l’ora d’aria (max 30 min)")
        "custody-yard-sit":return choose("Sit outdoors","Siediti all’aperto")+" · 15 min"
        "custody-library":return choose("Borrow a book","Prendi un libro")+" · 10 min"
        "custody-work":return choose("Institutional chores","Lavori interni")+" · 30 min · €2"
    return pair(label)

static func custody_message(value: String) -> String:
    var options=[["Meal served.","Pasto servito."],["You drank water.","Hai bevuto acqua."],["You washed at the sink.","Ti sei lavato."],["You rested on the bed.","Hai riposato."],["You finished a short exercise session.","Hai finito gli esercizi."]]
    var result:=value
    for item in options:
        result=result.replace(item[0]+" / "+item[1],choose(item[0],item[1]))
    if italian():
        result=result.replace("Elapsed: ","Tempo trascorso: ").replace(" day(s), "," g, ").replace(" minute(s)."," min.")
    return result

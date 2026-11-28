extends RefCounted
## Decode only valid response bodies; retain useful transport diagnostics.
static func decode(body: PackedByteArray) -> Dictionary:
    if body.is_empty():return {}
    var parser:=JSON.new()
    if parser.parse(body.get_string_from_utf8())!=OK:return {}
    return parser.data if parser.data is Dictionary else {}

static func describe(result: int,code: int,parsed: Dictionary) -> String:
    if result==HTTPRequest.RESULT_TIMEOUT:
        return "Response timed out / Tempo di risposta scaduto. Try again."
    if result!=HTTPRequest.RESULT_SUCCESS:
        return "Connection error / Errore di connessione (%d)." % result
    if not str(parsed.get("message","")).is_empty():return str(parsed["message"])
    if code==200 and not parsed.is_empty():return ""
    if code>=500:return "Java server error / Errore server (HTTP %d). See data/vigevano-server.log." % code
    if code!=200:return "Request rejected / Richiesta rifiutata (HTTP %d)." % code
    return "Invalid server response / Risposta server non valida."

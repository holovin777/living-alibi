#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
REGION=wide
SERVER_ONLY=false
CLIENT_ONLY=false
REFRESH=false
PREVIEW=false
TEST_ADULT=false
for arg in "$@"; do
    case "$arg" in
        --wide|--map) ;;
        --server-only) SERVER_ONLY=true ;;
        --client-only) CLIENT_ONLY=true ;;
        --refresh) REFRESH=true ;;
        --preview-only) PREVIEW=true ;;
        --test-adult) TEST_ADULT=true ;;
        *) echo "Unknown option: $arg. Run bash play.sh --help." >&2; exit 2 ;;
    esac
done
if [[ "$SERVER_ONLY" == true && ( "$CLIENT_ONLY" == true || "$PREVIEW" == true ) ]] || [[ "$CLIENT_ONLY" == true && ( "$PREVIEW" == true || "$TEST_ADULT" == true ) ]]; then
    echo "Incompatible launch options." >&2; exit 2
fi
if [[ "$SERVER_ONLY" != true ]]; then
    if command -v godot >/dev/null 2>&1; then GODOT=godot
    elif command -v godot4 >/dev/null 2>&1; then GODOT=godot4
    else echo "Godot 4 required."; exit 1; fi
    source "$ROOT/tools/game_gpu.sh"
    configure_game_gpu
fi
MAP="data/vigevano-wide"
echo "Living Alibi: full Vigevano map ($MAP.json)"
command -v python3 >/dev/null || { echo "Python 3 required."; exit 1; }
valid_map() {
    [[ -s "$MAP.json" ]] && python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); assert d["schema"] == 2 and d.get("detail_version",0) == 12 and d.get("region") == sys.argv[2] and d.get("chunks") and d.get("graph",{}).get("edges")' "$MAP.json" "$REGION" 2>/dev/null
}
if ! valid_map || [[ "$REFRESH" == true ]]; then
    imported=false
    if [[ -n "${LIVING_ALIBI_OSM_PBF:-}" ]]; then
        if python3 tools/import_vigevano.py --region "$REGION" --input "$MAP.osm" --output "$MAP.json" --pbf "$LIVING_ALIBI_OSM_PBF"; then
            imported=true
        fi
    fi
    if [[ "$imported" != true && -s "$MAP.osm" && "$REFRESH" != true ]]; then
        if python3 tools/import_vigevano.py --region "$REGION" --input "$MAP.osm" --output "$MAP.json"; then imported=true; fi
    fi
    if [[ "$imported" != true ]]; then
        if python3 tools/import_vigevano.py --region "$REGION" --input "$MAP.osm" --output "$MAP.json" --download; then
            imported=true
        elif valid_map; then
            echo "Map refresh unavailable; using the existing $REGION map." >&2
            imported=true
        elif [[ -s "$MAP.osm" ]] && python3 tools/import_vigevano.py --region "$REGION" --input "$MAP.osm" --output "$MAP.json"; then
            echo "Using cached OSM data." >&2
            imported=true
        fi
    fi
    if [[ "$imported" != true ]] || ! valid_map; then
        echo "Cannot load the $REGION map. No compatible cached map is available." >&2
        echo "Completed tiles are kept in $MAP.tiles-v2. Run the same command to resume." >&2
        echo "Retry bash play.sh to resume the full map import." >&2
        echo "Your SQLite save has not been reset." >&2
        exit 1
    fi
fi
python3 tools/geo_ducale.py "$MAP.json"
if [[ "$SERVER_ONLY" != true ]]; then
if ! bash "$ROOT/tools/install-realistic-vehicles.sh" --auto; then
    echo "Some realistic vehicle assets are unavailable; using bundled models where needed." >&2
fi
"$GODOT" --headless --path "$ROOT/godot" --import
# Import can succeed despite a script parse error. Refuse to start a broken client.
for script in GeoArchitecture.gd GeoInterior.gd GeoVehicleEffects.gd GeoCockpit.gd GeoPedestrianRagdoll.gd GeoResidents.gd GeoBackgroundMusic.gd VigevanoPreview.gd; do
    if ! "$GODOT" --headless --path "$ROOT/godot" --check-only --script "res://scripts/$script"; then
        echo "Godot script check failed: $script. SQLite save untouched." >&2
        exit 1
    fi
done
fi
run_client() {
    mkdir -p "$ROOT/data"
    echo "Client log: $ROOT/data/godot.log"
    "${GODOT_COMMAND[@]}" --path "$ROOT/godot" res://scenes/vigevano.tscn -- "--city-map=$ROOT/$MAP.json" "$@" 2>&1 | tee "$ROOT/data/godot.log"
}
if [[ "$PREVIEW" == true ]]; then
    run_client
    exit
fi
if [[ "$CLIENT_ONLY" == true ]]; then
    curl -fsS --max-time 10 http://127.0.0.1:8091/geo/nearby >/dev/null || { echo "Start the geographic server or SSH tunnel on port 8091." >&2; exit 1; }
    run_client --geo-world
    exit
fi
for cmd in python3 java mvn curl; do
    command -v "$cmd" >/dev/null || { echo "$cmd required for the shared Java world."; exit 1; }
done
if curl -fsS --max-time 1 http://127.0.0.1:8080/api/v1/world >/dev/null 2>&1 || curl -fsS --max-time 1 http://127.0.0.1:8091/geo/nearby >/dev/null 2>&1; then
    echo "Living Alibi already running. Close the other server first."; exit 1
fi
source "$ROOT/tools/game_dialogue.sh"
configure_game_dialogue
python3 tools/export_geo_population.py "$MAP.json" "$MAP-graph.tsv"
echo "Building shared Java world and Spring API..."
mvn -q -DskipTests install
mvn -q -f server/pom.xml -DskipTests package
SAVE="$ROOT/data/world.db"
if [[ "$TEST_ADULT" == true ]]; then
    SAVE="$ROOT/data/test-adult.db"
    echo "Adult test world: $SAVE (normal world.db untouched)."
fi
POPULATION="${LIVING_ALIBI_POPULATION:-5000}"
if [[ ! "$POPULATION" =~ ^[0-9]{1,5}$ ]] || (( 10#$POPULATION < 12 || 10#$POPULATION > 24000 )); then
    echo "Population must be between 12 and 24000." >&2; exit 2
fi
POPULATION=$((10#$POPULATION))
echo "City population target: $POPULATION persistent residents (existing identities preserved)."
# Preserve a consistent pre-expansion snapshot once per requested target.
# SQLite backup includes committed WAL data, unlike copying a live database file.
if [[ -s "$SAVE" ]]; then
    python3 - "$SAVE" "$POPULATION" <<'PY_BACKUP'
import os, sqlite3, sys
from pathlib import Path
source = Path(sys.argv[1])
target = int(sys.argv[2])
backup = source.with_name(source.stem + ".before-population-" + str(target) + ".db")
if not backup.exists():
    temporary = backup.with_suffix(".tmp")
    try:
        with sqlite3.connect(source.as_uri() + "?mode=ro", uri=True) as src:
            with sqlite3.connect(temporary) as dst:
                src.backup(dst)
        os.replace(temporary, backup)
        print("Pre-launch world backup:", backup)
    finally:
        temporary.unlink(missing_ok=True)
PY_BACKUP
fi
if [[ "$SERVER_ONLY" == true ]]; then
    echo "Persistent geographic server: http://127.0.0.1:8091 (save: $SAVE)"
    exec java -jar server/target/living-alibi-server-1.16.0.jar --living-alibi.population="$POPULATION" --server.port=8091 --server.address=127.0.0.1 --living-alibi.database="$SAVE" --living-alibi.test-adult="$TEST_ADULT" --living-alibi.geo-graph="$ROOT/$MAP-graph.tsv" --living-alibi.persistent-world=true
fi
java -jar server/target/living-alibi-server-1.16.0.jar --living-alibi.population="$POPULATION" --server.port=8091 --server.address=127.0.0.1 --living-alibi.database="$SAVE" --living-alibi.test-adult="$TEST_ADULT" --living-alibi.geo-graph="$ROOT/$MAP-graph.tsv" >data/vigevano-server.log 2>&1 &
SERVER_PID=$!
cleanup(){ kill "$SERVER_PID" 2>/dev/null || true; wait "$SERVER_PID" 2>/dev/null || true; }
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
READY=false
for _ in {1..600}; do
    if curl -fsS --max-time 2 http://127.0.0.1:8091/geo/nearby >/dev/null 2>&1; then READY=true; break; fi
    kill -0 "$SERVER_PID" 2>/dev/null || break
    sleep 1
done
if [[ "$READY" != true ]]; then
    echo "Shared Java world failed."; tail -n 20 data/vigevano-server.log; exit 1
fi
run_client --geo-world

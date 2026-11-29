#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
if command -v godot >/dev/null 2>&1; then GODOT=godot
elif command -v godot4 >/dev/null 2>&1; then GODOT=godot4
else echo "Godot 4 required."; exit 1; fi
source "$ROOT/tools/game_gpu.sh"
configure_game_gpu
REGION=central
REFRESH=false
PREVIEW=false
TEST_ADULT=false
for arg in "$@"; do
    case "$arg" in
        --wide) REGION=wide ;;
        --refresh) REFRESH=true ;;
        --preview-only) PREVIEW=true ;;
        --test-adult) TEST_ADULT=true ;;
        *) echo "Usage: bash play.sh --map [--wide] [--refresh] [--preview-only] [--test-adult]" >&2; exit 2 ;;
    esac
done
MAP="data/vigevano"
if [[ "$REGION" == wide ]]; then MAP="data/vigevano-wide"; fi
command -v python3 >/dev/null || { echo "Python 3 required."; exit 1; }
valid_map() {
    [[ -s "$MAP.json" ]] && python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); assert d["schema"] == 2 and d.get("detail_version",0) == 10 and d.get("region") == sys.argv[2] and d.get("chunks") and d.get("graph",{}).get("edges")' "$MAP.json" "$REGION" 2>/dev/null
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
        echo "Or use bash play.sh for the built-in town (no OSM download)." >&2
        echo "Your SQLite save has not been reset." >&2
        exit 1
    fi
fi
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
if [[ "$PREVIEW" == true ]]; then
    exec "${GODOT_COMMAND[@]}" --path "$ROOT/godot" res://scenes/vigevano.tscn -- "--city-map=$ROOT/$MAP.json"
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
POPULATION="${LIVING_ALIBI_POPULATION:-1200}"
echo "City population target: $POPULATION persistent residents (existing identities preserved)."
java -jar server/target/living-alibi-server-1.16.0.jar --living-alibi.population="$POPULATION" --server.port=8091 --server.address=127.0.0.1 --living-alibi.database="$SAVE" --living-alibi.test-adult="$TEST_ADULT" --living-alibi.geo-graph="$ROOT/$MAP-graph.tsv" >data/vigevano-server.log 2>&1 &
SERVER_PID=$!
cleanup(){ kill "$SERVER_PID" 2>/dev/null || true; wait "$SERVER_PID" 2>/dev/null || true; }
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
READY=false
for _ in {1..180}; do
    if curl -fsS --max-time 2 http://127.0.0.1:8091/geo/nearby >/dev/null 2>&1; then READY=true; break; fi
    kill -0 "$SERVER_PID" 2>/dev/null || break
    sleep 1
done
if [[ "$READY" != true ]]; then
    echo "Shared Java world failed."; tail -n 20 data/vigevano-server.log; exit 1
fi
"${GODOT_COMMAND[@]}" --path "$ROOT/godot" res://scenes/vigevano.tscn -- "--city-map=$ROOT/$MAP.json" --geo-world

#!/usr/bin/env bash
# One public launcher. All gameplay uses the same expanded Vigevano map.
set -Eeuo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
usage() {
    cat <<'EOF'
Living Alibi — Vigevano
Usage:
  bash play.sh                 Play on the full city map.
  bash play.sh --check         Check installed dependencies.
  bash play.sh --refresh       Refresh the same city's geographic data.
  bash play.sh --preview-only  Explore the same map without touching the save.
  bash play.sh --test-adult    Separate adult test save, same city.
  bash play.sh --server-only   Run the persistent geographic server.
  bash play.sh --client-only   Connect to the geographic server (port 8091).
  bash play.sh --help          Show this help.
  --wide and --map are compatibility aliases, not different games.

Save: data/world.db. Map: data/vigevano-wide.json.
Requires JDK 21+, Maven 3.9+, Python 3, curl, Godot 4.
Use prime-run bash play.sh for NVIDIA or DRI_PRIME=1 bash play.sh for Mesa.
EOF
}
args=()
for arg in "$@"; do
    case "$arg" in
        --wide|--map|play) ;; # retired mode selectors
        --help|-h) usage; exit 0 ;;
        --check)
            for cmd in java mvn python3 curl; do
                command -v "$cmd" >/dev/null || { echo "Missing $cmd" >&2; exit 1; }
            done
            if command -v godot >/dev/null; then GODOT=godot
            elif command -v godot4 >/dev/null; then GODOT=godot4
            else echo "Godot 4 required." >&2; exit 1; fi
            java -version
            "$GODOT" --version
            echo "Map: $ROOT/data/vigevano-wide.json"
            echo "Save: $ROOT/data/world.db"
            exit 0 ;;
        --refresh|--preview-only|--test-adult|--server-only|--client-only) args+=("$arg") ;;
        *) usage >&2; echo "Unknown option: $arg" >&2; exit 2 ;;
    esac
done
exec bash "$ROOT/tools/launch-geographic.sh" "${args[@]}"

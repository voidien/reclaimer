#!/usr/bin/env bash
# Every perf scene in the running test client, a shot and `/vrclient framecost 120` each, kept as a run and compared with the one before
# (ideas n1201e-perf-sweep-tool and n1201d-framecost-baseline). Changes no game code; it rebuilds each scene in the test client's world
# (as `/void_reclaimer scene` does), moves the player, presses F5 and times frames.
#
#   tools/client-test/perf-sweep.sh                 every scene: arena (the body in third person), launch, then each PERF_ scene of TestScenes.Scene
#   tools/client-test/perf-sweep.sh --scenes a,b    just these scenes, in this order (names as `/void_reclaimer scene` takes them)
#   tools/client-test/perf-sweep.sh --diff-only     compare the two kept runs again, no client needed
#   tools/client-test/perf-sweep.sh --list          the scenes a whole sweep runs
#
# Needs this checkout's test client running (tools/client-test/quick.sh start) and in first person when it begins: the arena's look
# presses F5 once for the body behind you and twice more afterwards, back to first person. In each scene it waits for the scene to be built,
# then PERF_SETTLE seconds (5) for chunks to settle, takes the shot perf-<scene> (build/client-shots), runs the frame cost over 120 frames
# and copies the new logs/framecost-*.txt to build/perf-sweep/<run>/<scene>.txt, beside the shot. The run becomes build/perf-sweep/last and
# the one before it build/perf-sweep/prev (symlinks), and tools/client-test/perf_diff.py prints, per scene, the game's drawing and the whole
# frame then and now and each path whose mean grew by more than 20% and 50 µs. Watch the drawing: the whole frame holds the frame limiter's
# wait (about 8.4 ms at the test client's 120). Earlier run folders stay in build/perf-sweep until `./gradlew clean`.
# VR_SWEEP_ASSUME_GAME=1 skips the check for a running game, for the tool's own test (tools/test_perf_diff.py) with a stand-in quick.sh.
set -u
cd "$(dirname "$0")/../.."
ROOT=$PWD
QUICK="$ROOT/tools/client-test/quick.sh"
SWEEPS=build/perf-sweep
SETTLE=${PERF_SETTLE:-5}
WAIT=${PERF_WAIT:-60}
FRAMES=120

# The scenes, in the enum's order: a new PERF_ scene joins by itself.
scenes() {
    echo arena
    echo launch
    sed -n '/public enum Scene {/,/;/p' src/main/java/com/voidreclaimer/debug/TestScenes.java | grep -oE '\bPERF_[A-Z0-9_]+\b' | tr 'A-Z' 'a-z'
}

compare() {
    python3 -I "$ROOT/tools/client-test/perf_diff.py" "$SWEEPS/prev" "$SWEEPS/last"
}

chosen=""
case "${1:-}" in
    --list) scenes; exit 0 ;;
    --diff-only)
        [ -e "$SWEEPS/last" ] || { echo "no sweep kept yet: run tools/client-test/perf-sweep.sh with the test client up" >&2; exit 1; }
        compare
        exit $?
        ;;
    --scenes)
        [ -n "${2:-}" ] || { echo "usage: perf-sweep.sh --scenes arena,perf_holo" >&2; exit 2; }
        chosen=$(tr ',' '\n' <<< "$2" | sed '/^$/d')
        known=$(scenes)
        while IFS= read -r scene; do
            grep -qxF "$scene" <<< "$known" || { echo "no scene $scene; the sweep's scenes: $(tr '\n' ' ' <<< "$known")" >&2; exit 2; }
        done <<< "$chosen"
        ;;
    "") chosen=$(scenes) ;;
    *) sed -n '2,/^set -u$/p' "$0" | sed '$d' | sed 's/^# \?//'; exit 2 ;;
esac

# Only this checkout's game, as quick.sh's own pid() finds it.
if [ -z "${VR_SWEEP_ASSUME_GAME:-}" ] && ! ps -eo args | grep "java -Dfml.modFolders" | grep -F "$ROOT/build/" | grep -E "clientRunVmArgs" | grep -qv grep; then
    echo "no game running: use quick.sh start" >&2
    exit 1
fi

run="$(date +%Y-%m-%d_%H.%M.%S)"
out="$SWEEPS/$run"
mkdir -p "$out" run/logs
# The client's renderer, kept with the run: Xvfb's client draws with Mesa's llvmpipe on the CPU unless started with VR_GPU=1
# (docs/machine.md), and then the game's drawing, and any path that waits on it, says nothing of a graphics card (perf-1212b).
renderer="$(grep -m1 -h 'OpenGL Renderer:' run/logs/latest.log 2>/dev/null | sed 's/.*OpenGL Renderer: //')"
if [ -n "$renderer" ]; then
    echo "$renderer" > "$out/renderer.txt"
    case "$renderer" in
        *llvmpipe*|*softpipe*) echo "renderer: $renderer, drawing on the CPU: the drawing and the paths that wait on it are not a card's; start the client with VR_GPU=1 (docs/machine.md)" >&2 ;;
    esac
fi
marker="$out/.marker"
measured=0

# Waits for a framecost file written after the marker, then for its size to hold still, and prints its path.
await_table() {
    local deadline=$((SECONDS + WAIT)) file size
    while [ $SECONDS -lt $deadline ]; do
        file=$(find run/logs -maxdepth 1 -name 'framecost-*.txt' -newer "$marker" 2>/dev/null | sort | tail -n 1)
        if [ -n "$file" ]; then
            size=-1
            until [ "$size" = "$(stat -c %s "$file")" ]; do size=$(stat -c %s "$file"); sleep 0.3; done
            echo "$file"
            return 0
        fi
        sleep 0.25
    done
    return 1
}

mapfile -t list <<< "$chosen"
for scene in "${list[@]}"; do
    "$QUICK" cmd "/void_reclaimer scene $scene" > /dev/null || { echo "$scene: the game took no command; stopping" >&2; break; }
    [ "$scene" = arena ] && "$QUICK" key F5
    sleep "$SETTLE"
    "$QUICK" shot "perf-$scene" > /dev/null && cp "build/client-shots/perf-$scene.png" "$out/$scene.png" 2>/dev/null
    touch "$marker"
    sleep 0.05
    "$QUICK" cmd "/vrclient framecost $FRAMES" > /dev/null
    if table=$(await_table); then
        cp "$table" "$out/$scene.txt"
        echo "$scene" >> "$out/scenes.txt"
        measured=$((measured + 1))
        echo "$scene: $(grep -m1 '^Frame cost over' "$out/$scene.txt" | sed -E 's/^Frame cost over ([0-9]+) frames \(([^)]*)\): the whole frame ([^;]*); [^;]*drawing of it ([^;]*); ours ([0-9.]+ µs mean).*/\1 frames (\2), drawing \4, whole frame \3 (frame limit in it), ours \5/')"
    else
        echo "$scene: no framecost file in run/logs after ${WAIT}s" >&2
    fi
    [ "$scene" = arena ] && { "$QUICK" key F5; sleep 0.2; "$QUICK" key F5; }
done < /dev/null
rm -f "$marker"

if [ "$measured" -eq 0 ]; then
    rm -rf "$out"
    echo "nothing measured: the kept runs are as they were" >&2
    exit 1
fi
# The run before becomes prev; links are relative, so the folder can move.
if [ -L "$SWEEPS/last" ]; then
    ln -sfn "$(readlink "$SWEEPS/last")" "$SWEEPS/prev"
fi
ln -sfn "$run" "$SWEEPS/last"
echo "kept as $ROOT/$SWEEPS/last ($run), $measured of ${#list[@]} scenes"
echo
compare

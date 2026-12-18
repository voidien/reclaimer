#!/usr/bin/env bash
# The display API's worst cases timed in a checkout's test client (perf-ab --stress; the owner's yes of 2026-12-16, n1216b-idea-perfab-stress).
#
#   tools/client-test/display-stress.sh [--cases none,tris,shapes,mesh,moving] CHECKOUT OUT
#
# CHECKOUT is the checkout whose test client is timed (its own quick.sh drives it; perf-ab.sh passes a detached worktree at a commit).
# The client plays a copy of the test world, never the world itself: CHECKOUT/run/saves/vrstress is made fresh from VR_STRESS_SAVE (by
# default this checkout's run/saves/vrtest, else the primary checkout's), and is deleted at the end with the client stopped. The player
# is made creative with the showcase kit and a HUD Link Mk II, and given an advanced pocket computer, which display-stress.lua is put on
# (quick.sh ccput) and run from (quick.sh ccrun). Each case (tris, shapes, moving by default; `none` times the same scene with nothing
# drawn; `mesh` one mesh of 8192 triangles) runs, the screen closes, a shot goes to OUT/CASE.png and `quick.sh framecost 300` writes
# OUT/CASE-frame.txt. They run in the order none, tris, shapes, mesh, moving:
# moving never ends, so it goes last. A case whose program did not say "putAll true", or whose table does not hold the AR stage (nothing
# was drawn), is said and its table is not kept. Exit status 1 when any case failed. The client starts with VR_GPU as set (perf-ab sets 1).
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
CASES_ALL="none tris shapes mesh moving"
cases="tris,shapes,moving"
usage() { sed -n '2,/^set -u$/p' "$0" | sed '$d' | sed 's/^# \?//' >&2; exit 2; }
while [ $# -gt 0 ]; do
    case "$1" in
        --cases) [ -n "${2:-}" ] || usage; cases=$2; shift 2 ;;
        -*) usage ;;
        *) break ;;
    esac
done
[ $# -eq 2 ] || usage
for c in ${cases//,/ }; do
    [[ " $CASES_ALL " == *" $c "* ]] || { echo "display-stress: no case $c (the cases: ${CASES_ALL// /, })" >&2; exit 2; }
done
CHECKOUT=$(cd "$1" 2>/dev/null && pwd) || { echo "display-stress: no checkout $1" >&2; exit 2; }
[ -x "$CHECKOUT/tools/client-test/quick.sh" ] || { echo "display-stress: $CHECKOUT has no tools/client-test/quick.sh" >&2; exit 2; }
mkdir -p "$2" || exit 2
OUT=$(cd "$2" && pwd)

WORLD=vrstress
copy=$CHECKOUT/run/saves/$WORLD
src=${VR_STRESS_SAVE:-}
if [ -z "$src" ]; then
    primary=$(cd "$(git -C "$ROOT" rev-parse --git-common-dir)/.." && pwd)
    for from in "$ROOT" "$primary"; do
        [ -d "$from/run/saves/vrtest" ] && { src=$from/run/saves/vrtest; break; }
    done
fi
[ -n "$src" ] && [ -d "$src" ] || { echo "display-stress: no world to copy (VR_STRESS_SAVE, or run/saves/vrtest here or in the primary checkout)" >&2; exit 2; }
src=$(cd "$src" && pwd)
[ "$src" != "$copy" ] || { echo "display-stress: $src is the copy itself: name another world in VR_STRESS_SAVE" >&2; exit 2; }

Q=$CHECKOUT/tools/client-test/quick.sh
XT="python3 -I $CHECKOUT/tools/client-test/xt.py"
export VR_WORLD=$WORLD
# The client stops and the copy goes whatever happens, so the next run (or another checkout's client) starts clean.
trap '"$Q" stop >/dev/null 2>&1; rm -rf "$copy"' EXIT

rm -rf "$copy"
mkdir -p "$CHECKOUT/run/saves"
cp -a "$src" "$copy" && rm -f "$copy/session.lock" || { echo "display-stress: could not copy $src" >&2; exit 1; }
# A fresh worktree has no options; quick.sh's own seed would take them from the world's checkout, which this copy skips.
[ -e "$CHECKOUT/run/options.txt" ] || cp "$(dirname "$(dirname "$(dirname "$src")")")/run/options.txt" "$CHECKOUT/run/options.txt" 2>/dev/null
echo "display-stress: $CHECKOUT on a copy of $src; cases ${cases//,/ }; tables to $OUT"

"$Q" start "$WORLD" || exit 1
sleep 15
for command in "/gamemode creative" "/void_reclaimer showcase kit" "/void_reclaimer body hudlink @s remove" \
        "/void_reclaimer body hudlink @s fit void_reclaimer:hud_link_mk2" "/execute in void_reclaimer:deep_space run tp @s 0.5 99 0.5 0 0" \
        "/item replace entity @s hotbar.0 with computercraft:pocket_computer_advanced"; do
    "$Q" cmd "$command" > /dev/null
    sleep 2
done
sleep 3

failed=0
# One case's table: kept only when it holds the AR stage (the layer was drawn). $1 the case, $2 whether the AR stage must be in it.
measure() {
    local table=$OUT/$1-frame.txt
    sleep 3
    local shot
    shot=$("$Q" shot "stress-$1" 2>/dev/null) && cp "$shot" "$OUT/$1.png"
    "$Q" framecost 300 "$table" > "$OUT/$1-framecost.out" 2>&1 || { echo "$1: framecost failed: $(tail -n 1 "$OUT/$1-framecost.out")"; rm -f "$table"; failed=1; return; }
    if [ "$2" = 1 ] && ! grep -q '^  render/ar/ArRenderer stage: ' "$table"; then
        echo "$1: the AR stage did not run in its frames (nothing drawn): table left out"
        mv "$table" "$OUT/$1-frame.not-drawn.txt"
        failed=1
        return
    fi
    echo "$1: $(grep -m1 '^  render/ar/ArRenderer stage: ' "$table" || echo 'no AR stage (as expected)')"
}

for c in $CASES_ALL; do
    [[ ",$cases," == *",$c,"* ]] || continue
    if [ "$c" = none ]; then
        measure none 0
        continue
    fi
    # The pocket computer's screen, at its shell prompt.
    "$Q" use; sleep 4
    if [ -z "${VR_CC_ID:-}" ]; then
        put=$("$Q" ccput "$HERE/display-stress.lua" stress) || { echo "$put"; echo "display-stress: the program could not be put on the computer"; exit 1; }
        export VR_CC_ID=$(sed -nE 's/.* on computer ([0-9]+) as .*/\1/p' <<< "$put")
        [ -n "$VR_CC_ID" ] || { echo "display-stress: no computer id in: $put"; exit 1; }
    fi
    # moving never ends: ccrun gives up after VR_CC_WAIT seconds with what it showed, and the program goes on.
    said=$(VR_CC_WAIT=$([ "$c" = moving ] && echo 5 || echo 30) "$Q" ccrun stress "$c" 2>&1)
    "$Q" key Escape; sleep 2
    if ! grep -q 'putAll[[:space:]]*true' <<< "$said"; then
        echo "$c: the program did not put its layer: ${said//$'\n'/ | }"
        failed=1
        continue
    fi
    measure "$c" 1
done
exit $failed

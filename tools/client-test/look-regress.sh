#!/usr/bin/env bash
# The look regression check (the owner's yes, 2026-12-15): every /vrphoto screen twin and state, and a few world scenes, shot in one client
# run and compared with an approved baseline, so a rendering change that quietly changes a look shows. Run it in a checkout under
# tools/heavy.sh, with no client running (it starts and stops its own):
#
#   tools/heavy.sh tools/client-test/look-regress.sh record [--dir DIR] [PATTERN...]
#   tools/heavy.sh tools/client-test/look-regress.sh check  [--dir DIR] [--tolerance T] [PATTERN...]
#
# record keeps the pictures as the baseline in DIR, and the world they were shot in as DIR/world when it has none (every check plays in a copy of it) (default ~/Projects/reclaimer-audit/look-baselines, or $LOOK_REGRESS_DIR; never in git),
# with manifest.json naming the commit they came from (the last that changed src/); recording a part of the list (PATTERN) keeps the
# rest of the baseline. check shoots the same looks here and writes build/look-regress/report.txt: each look same, changed (its marked picture and how many pixels), missing or
# new; it exits 1 when one changed beyond the tolerance (default 0.02% of the picture; "T" is pixels, "T%" a share) or went missing.
# A PATTERN is a look's name with * and ? (control, control:empty, vanilla_*, scene:*); a bare screen name takes its states too.
# The pictures are kept stable: the HUD and chat hidden (F1), JEI's list off, the time and weather fixed, the player at the arena with a
# Drone body and an empty inventory, the pointer off each panel. The save goes back as it was. The pure part: look_regress.py.
set -u
cd "$(dirname "$0")/../.." || exit 1
mode=${1:-}
case "$mode" in record|check) shift ;; -h|--help) sed -n '2,15p' "$0"; exit 0 ;;
    *) echo "usage: tools/heavy.sh tools/client-test/look-regress.sh record|check [--dir DIR] [--tolerance T] [PATTERN...]" >&2; exit 2 ;; esac
dir=${LOOK_REGRESS_DIR:-$HOME/Projects/reclaimer-audit/look-baselines}
tolerance=""
patterns=()
while [ $# -gt 0 ]; do
    case "$1" in
        --dir) dir=${2:?--dir needs a folder}; shift ;;
        --tolerance) tolerance=${2:?--tolerance needs a value}; shift ;;
        -*) echo "look-regress.sh: no option $1 (see --help)" >&2; exit 2 ;;
        *) patterns+=("$1") ;;
    esac
    shift
done
if [ "$mode" = check ] && [ ! -f "$dir/manifest.json" ]; then
    echo "look-regress.sh: no baseline in $dir: record one first" >&2; exit 2
fi
PY="python3 -I $PWD/tools/client-test/look_regress.py"
work=build/look-regress
now=$work/current
rm -rf "$now" && mkdir -p "$now" || exit 1
started=$SECONDS

export LOOK_NOJEI=1
# The baseline was shot with whatever stands in its pinned world, and every check plays in a copy of that: cleared, a scene would read changed.
export LOOK_LEFTOVERS=keep
# The world the baseline was shot in, kept beside it (DIR/world): every check plays in a copy of it, so a checkout's own milestones and
# hints never change a look (n1217h-idea-look-clean-progress). A checkout with no save yet starts from it too.
if [ -d "$dir/world" ]; then
    [ -d run/saves/vrtest ] || { mkdir -p run/saves && cp -a "$dir/world" run/saves/vrtest; } || exit 1
    # quick.sh's seed copies the options only with a world, and this checkout has its world now: with no options the client stops at
    # the first-launch screen and never joins. The primary checkout's, as seed would take.
    primary=$(git worktree list --porcelain | sed -n '1s/^worktree //p')
    [ -e run/options.txt ] || [ "$primary" = "$PWD" ] || cp "$primary/run/options.txt" run/options.txt || exit 1
    export LOOK_WORLD="$dir/world"
fi
# The save put back after; a checkout with none yet gets a copy from quick.sh start, which may then stay.
[ -d run/saves/vrtest ] && export LOOK_SAVE=vrtest
# shellcheck source=look_lib.sh
source tools/client-test/look_lib.sh
look_init look-regress || exit 1
# The baseline is shot at GUI scale 2, the primary checkout's. A checkout left at auto (0: 3 in this window) or 3 draws every screen at
# another size, and every look reads changed (closing-warning's ship, 2026-12-19: 119 of 121). Pinned for the run; look_done puts the
# checkout's own options back.
LOOK_SCALE=2
if [ -e run/options.txt ] && [ "$(sed -n 's/^guiScale:\(.*\)$/\1/p' run/options.txt | head -n 1)" != "$LOOK_SCALE" ]; then
    look_keep run/options.txt
    if grep -q '^guiScale:' run/options.txt; then sed -i "s/^guiScale:.*/guiScale:$LOOK_SCALE/" run/options.txt
    else echo "guiScale:$LOOK_SCALE" >> run/options.txt; fi
fi
# The client with JEI's item list off (LOOK_NOJEI: a new item would otherwise change every container's picture).
look_start || exit 1
# A fixed place and sky behind every screen: the arena, built the same each time, then survival with a Drone body and nothing held.
$Q safe >/dev/null
for c in "/gamerule doDaylightCycle false" "/gamerule doWeatherCycle false" "/time set 6000" "/weather clear" \
         "/gamemode survival" "/void_reclaimer body preset @s drone" "/clear @s"; do
    $Q cmd "$c" >/dev/null
done
# Every body's idle held on its first frame, in the scenes and in the screens that draw one: a picture caught it a frame earlier or later
# (look-arena-drone-still), and the gyroscope Drone's moved the assembly view past what an animated look may differ by (look-idle-still).
$Q cmd "/vrphoto still true" >/dev/null
look_sleep 3
$Q key F1
look_sleep 1

# The list of screens, as the game names them now.
mark=$(stat -c %s build/client-test.log)
$Q cmd "/vrphoto screen" >/dev/null
look_sleep 2
tail -c +"$((mark + 1))" build/client-test.log > "$work/catalogue.txt"
mapfile -t looks < <($PY looks "$work/catalogue.txt" "${patterns[@]}")
[ ${#looks[@]} -gt 0 ] || { echo "look-regress.sh: no look matches ${patterns[*]:-the list} (catalogue: $work/catalogue.txt)" >&2; exit 2; }
echo "${#looks[@]} looks"

shoot() { $Q shot "look-regress-now" >/dev/null && mv build/client-shots/look-regress-now.png "$now/$1"; }
scene() {
    $Q key F1  # the HUD back for the photo sheet, which hides it itself
    $Q cmd "/gamemode creative" >/dev/null
    $Q cmd "/void_reclaimer scene arena" >/dev/null
    case "$1" in
        arena-drone) $Q cmd "/void_reclaimer body preset @s drone" >/dev/null ;;
        arena-mech) $Q cmd "/void_reclaimer body preset @s mech full" >/dev/null ;;
    esac
    # The body turned to the scene's view at once: a standing Mech faces by its body yaw, which keeps up to 50 degrees of the turns
    # before, and the sheet stands in front of it, so the picture moved from run to run (look-arena-mech-stable).
    $Q cmd "/vrphoto face 0 0 body" >/dev/null
    look_sleep 3
    $Q photo look-regress-now >/dev/null && mv build/client-shots/look-regress-now.png "$now/$2"
    $Q key F1
}
# The creative inventory's twin opens only in creative; every other screen is shot in survival.
gamemode() { [ "$1" = "${mode_now:-survival}" ] || { $Q cmd "/gamemode $1" >/dev/null; mode_now=$1; look_sleep 1; }; }
for look in "${looks[@]}"; do
    file=$(printf '%s' "$look" | tr ':' '-').png
    case "$look" in
        scene:*) scene "${look#scene:}" "$file"; mode_now=creative ;;
        vanilla_creative|vanilla_creative:*) gamemode creative; look_open "$look"; shoot "$file"; look_close ;;
        *) gamemode survival; look_open "$look"; shoot "$file"; look_close ;;
    esac
    [ -f "$now/$file" ] && echo "$look" >> "$now/looks.txt"
    printf '.'
done
echo
look_done
echo "shot ${#looks[@]} looks in $((SECONDS - started)) s"

if [ "$mode" = record ]; then
    mkdir -p "$dir" || exit 1
    if [ ${#patterns[@]} -eq 0 ]; then rm -f "$dir"/*.png; fi
    cp "$now"/*.png "$dir"/ || exit 1
    # The baseline's list: the looks kept before that were not shot again, then this run's.
    [ -f "$dir/looks.txt" ] && [ ${#patterns[@]} -gt 0 ] && grep -vxFf "$now/looks.txt" "$dir/looks.txt" > "$now/kept.txt"
    cat "$now/kept.txt" "$now/looks.txt" 2>/dev/null > "$dir/looks.txt"
    $PY manifest "$dir" "$(git log -1 --format=%h -- src)$(git diff --quiet HEAD -- src || echo '+changes')" || exit 1
    # A baseline with no world pins the one it was shot in: this checkout's save, put back as it was before the run.
    if [ ! -d "$dir/world" ] && [ -d run/saves/vrtest ]; then
        rm -rf "$dir/world.new" && cp -a run/saves/vrtest "$dir/world.new" && rm -f "$dir/world.new/session.lock" && mv "$dir/world.new" "$dir/world" \
            && echo "pinned this checkout's world as the baseline's: $dir/world"
    fi
    echo "recorded $(wc -l < "$dir/looks.txt") looks in $dir"
    exit 0
fi
$PY check "$dir" "$now" "$work" ${tolerance:+--tolerance "$tolerance"} "${patterns[@]}"
status=$?
echo "report: $PWD/$work/report.txt"
exit $status

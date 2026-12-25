#!/usr/bin/env bash
# The shared pieces of a PR's look script (n1203u-idea-vk-look-lib, 2026-12-04): what the vanilla-kit look scripts each wrote out again.
# A look script is then a few lines, run in the branch's own worktree under tools/heavy.sh:
#
#   #!/usr/bin/env bash
#   source tools/client-test/look_lib.sh
#   look_init                       # the prefix is the branch name: every shot is build/client-shots/PREFIX-NAME.png
#   look_start                      # the client, survival with a Drone body, the inventory cleared
#   look_screens 176 166 vanilla_horse vanilla_horse:saddled   # each at GUI scale 2 and 3, panels cropped, one sheet
#   look_scene holo 10 64 -5       # a scene shot: 3 back and 2 up from that block, aimed above it, the goggles panel off
#   look_done
#
# or, for a plain list of /vrphoto screens, `tools/client-test/look.sh [options] SCREEN[:STATE]...`. Options come in the environment
# before look_init (look.sh sets them from its flags):
#   LOOK_PREFIX=NAME      the shots' prefix (default: the branch name, so two PRs never overwrite each other's shots)
#   LOOK_SAVE=WORLD       copy run/saves/WORLD aside now and put it back when the client has stopped (a look at a LIVE screen changes the save)
#   LOOK_WORLD=DIR        with LOOK_SAVE: play in a copy of the world in DIR instead of the checkout's own save, which goes back after
#                         (the look check's pinned world: a checkout's own milestones and hints never show; n1217h-idea-look-clean-progress)
#   LOOK_KEEP="FILE ..."  copy these files aside and put them back at the end (a config a look edits)
#   LOOK_NOJEI=1          start with JEI's item list and bookmarks off (its config's overlaysEnabled, put back at the end)
#   LOOK_WINDOW=WxH       a smaller window than 1280x720 (it ends with the client); the crops and points follow it. A failed resize stops the look
#   LOOK_SCALES="2 3"     the GUI scales look_screens shoots
#   LOOK_LEFTOVERS=keep   leave the parked bodies and wrecks of earlier looks near the player (list: only say which); look_start clears them
#   LOOK_FAST=1           no waits (the stub test of this file)
#   LOOK_Q, LOOK_XT, LOOK_OUT, LOOK_XDOTOOL   the quick.sh to call, the xt.py command, the shot folder and xdotool (the stub test)
# Everything a look needs from a screen's position is counted from the window (LOOK_WINDOW, 1280x720 by default) and the GUI scale, as
# quick.sh gclick does.

LOOK_ROOT=${LOOK_ROOT:-$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)}
LOOK_SCALE=${LOOK_SCALE:-2}

# Waits, scaled to nothing under LOOK_FAST.
look_sleep() { [ -n "${LOOK_FAST:-}" ] || sleep "$1"; }

# look_wait WHAT [ARGS...]: quick.sh wait (quick-wait): return as soon as a chat line, a screen, a still picture or the world comes, instead of
# a look_sleep that guesses (`look_wait screen Anvil`, `look_wait still 1`, `look_wait chat "Built test scene"`). Exit 1 on its timeout.
# `look_wait chat` counts from the last `$Q cmd` sent (--since-cmd, quick-wait-since), so a reply that came before the wait is not missed;
# a --since given is kept, and `$Q wait chat TEXT` counts only what comes after it.
look_wait() {
    if [ "${1:-}" = chat ] && [[ "${2:-}" != --since* ]]; then
        $Q wait chat --since-cmd "${@:2}"
    else
        $Q wait "$@"
    fi
}

# look_init [PREFIX]: the checkout's root as the working folder, the names, the facts file, and look_done on exit.
look_init() {
    cd "$LOOK_ROOT" || return 1
    Q=${LOOK_Q:-$LOOK_ROOT/tools/client-test/quick.sh}
    XT=${LOOK_XT:-python3 $LOOK_ROOT/tools/client-test/xt.py}
    OUT=${LOOK_OUT:-build/client-shots}
    LOOK_PREFIX=${1:-${LOOK_PREFIX:-$(git branch --show-current 2>/dev/null)}}
    LOOK_PREFIX=$(printf '%s' "$LOOK_PREFIX" | tr 'A-Z/_' 'a-z--' | tr -cd 'a-z0-9-')
    [ -n "$LOOK_PREFIX" ] || { echo "look_init: no shot prefix: give one, or run on a branch" >&2; return 1; }
    mkdir -p "$OUT"
    # Last run's shots of this prefix go, so a sheet never holds a stale panel. Only the ones it listed: a glob PREFIX-* would also take
    # the shots of a prefix that starts with this one (twin and twin-sheet).
    SHOTS_LIST="$OUT/$LOOK_PREFIX-shots.txt"
    if [ -f "$SHOTS_LIST" ]; then
        local old
        while IFS= read -r old; do [ -n "$old" ] && rm -f "$OUT/$old.png"; done < "$SHOTS_LIST"
    fi
    : > "$SHOTS_LIST"
    FACTS="$OUT/$LOOK_PREFIX-facts.txt"
    : > "$FACTS"
    LOOK_TMP=$(mktemp -d)
    LOOK_KEPT=()
    LOOK_SAVE_KEPT=""
    LOOK_FAILED=""
    if [ -n "${LOOK_SAVE:-}" ]; then
        [ -d "$LOOK_ROOT/run/saves/$LOOK_SAVE" ] || { echo "look_init: no save run/saves/$LOOK_SAVE to copy aside" >&2; return 1; }
        cp -a "$LOOK_ROOT/run/saves/$LOOK_SAVE" "$LOOK_TMP/save" || return 1
        LOOK_SAVE_KEPT=1
    fi
    if [ -n "${LOOK_WORLD:-}" ]; then
        [ -n "$LOOK_SAVE_KEPT" ] || { echo "look_init: LOOK_WORLD needs LOOK_SAVE, so the checkout's own save goes back" >&2; return 1; }
        [ -d "$LOOK_WORLD" ] || { echo "look_init: no world $LOOK_WORLD" >&2; return 1; }
        rm -rf "$LOOK_ROOT/run/saves/$LOOK_SAVE" && cp -a "$LOOK_WORLD" "$LOOK_ROOT/run/saves/$LOOK_SAVE" \
            && rm -f "$LOOK_ROOT/run/saves/$LOOK_SAVE/session.lock" || return 1
    fi
    for f in ${LOOK_KEEP:-}; do look_keep "$f"; done
    trap look_done EXIT
}

# look_keep FILE: copy a file aside, to be put back by look_done (a relative FILE is under LOOK_ROOT, wherever look_done runs).
look_keep() {
    local f=$1
    [ "${f#/}" != "$f" ] || f=$LOOK_ROOT/$f
    [ -f "$f" ] || return 0
    local n=${#LOOK_KEPT[@]}
    cp -a "$f" "$LOOK_TMP/keep$n" && LOOK_KEPT+=("$f")
}

# look_start: the client, then the usual setup: survival, a Drone body (locked inventory slots), a cleared inventory.
# When the client or its window does not come up, look_start fails, and a script that does not look at that gets no shots and ends with 1 from
# look_done: a look with no game behind it once said it passed, with nine empty pictures (2026-12-25).
look_start() {
    local jei=$LOOK_ROOT/run/config/jei/client/default/jei-client.ini
    if [ -n "${LOOK_NOJEI:-}" ]; then
        # A worktree whose client never ran has no such file, and JEI then starts with its list on: 112 of 142 looks "changed" by it
        # (2026-12-25). JEI fills in the rest of a file that names this one value; look_done takes it away again.
        if [ -f "$jei" ]; then
            look_keep "$jei"
            sed -i 's/^\(\s*overlaysEnabled = \).*/\1false/' "$jei"
        else
            mkdir -p "$(dirname "$jei")"
            LOOK_JEI_MADE=$jei
            printf '[ingredientList]\n\toverlaysEnabled = false\n' > "$jei"
        fi
    fi
    $Q start || { look_failed "the client did not start"; return 1; }
    look_sleep 15
    if [ -n "${LOOK_WINDOW:-}" ]; then look_window "$LOOK_WINDOW" || { look_failed "no window of $LOOK_WINDOW"; return 1; }; fi
    $Q cmd "/gamemode survival"
    $Q cmd "/void_reclaimer body preset @s drone"
    look_sleep 2
    $Q cmd "/clear @s"
    look_clear
}

look_failed() { LOOK_FAILED=1; echo "look_start: $1: this look takes no shots and fails" >&2; }

# look_clear [RADIUS]: says which parked bodies and wrecks of earlier looks stand near the player (48 blocks) and removes them (quick.sh
# leftovers: the test world vrtest alone). look_start does it where the player starts; a look that goes elsewhere calls it again there,
# before it parks a body of its own. LOOK_LEFTOVERS=keep leaves them, =list only says. What cannot be cleared stops no look.
look_clear() {
    case "${LOOK_LEFTOVERS:-clear}" in
        keep) return 0 ;;
        list) $Q leftovers "${1:-48}" list || true ;;
        *) $Q leftovers "${1:-48}" || true ;;
    esac
}

# look_window WxH: the game's window a different size (the Xvfb screen is 1280x720, so only smaller); the corner stays put. Both xdotool
# calls go to :99, the test client's display, as quick.sh's do: an agent's shell has no DISPLAY and a desktop's is :0.
look_window() {
    [[ "$1" =~ ^[0-9]+x[0-9]+$ ]] && [ "${1%x*}" -le 1280 ] && [ "${1#*x}" -le 720 ] \
        || { echo "look_window: $1 is not a size WxH within 1280x720" >&2; return 1; }
    local win xd=${LOOK_XDOTOOL:-xdotool}
    win=$(DISPLAY=:99 $xd search --onlyvisible --name 'Minecraft' 2>/dev/null | head -1)
    [ -n "$win" ] || { echo "look_window: no game window on :99" >&2; return 1; }
    DISPLAY=:99 $xd windowsize "$win" "${1%x*}" "${1#*x}" || { echo "look_window: the resize to $1 failed" >&2; return 1; }
    look_sleep 2
}

# look_win_w, look_win_h: the game window's size, LOOK_WINDOW or the full 1280x720.
look_win_w() { local w=${LOOK_WINDOW:-1280x720}; echo "${w%x*}"; }
look_win_h() { local w=${LOOK_WINDOW:-1280x720}; echo "${w#*x}"; }

# look_scale N: the GUI scale (quick.sh scale), remembered for the crops.
look_scale() { LOOK_SCALE=$1; $Q scale "$1"; look_sleep 3; }

# look_off: the pointer off any list row, so no tooltip covers the panel (a screen opened by /vrphoto screen puts it at the centre).
look_off() { $XT hover $(($(look_win_w) - 10)) $(($(look_win_h) - 20)); look_sleep 0.5; $XT move -5 -5; look_sleep 1; }

# look_px IX IY: the real pixel of a point of a screen's image (176 x 166 by default: LOOK_IMAGE=WxH) at the current scale, centred in the
# window as vanilla centres it (the GUI is the window over the scale, rounded up).
look_px() {
    local s=$LOOK_SCALE iw=${LOOK_IMAGE%x*} ih=${LOOK_IMAGE#*x} ww hh
    ww=$(look_win_w); hh=$(look_win_h)
    local gw=$(((ww + s - 1) / s)) gh=$(((hh + s - 1) / s))
    echo $((((gw - iw) / 2 + $1) * s)) $((((gh - ih) / 2 + $2) * s))
}
LOOK_IMAGE=${LOOK_IMAGE:-176x166}

# look_crop_box: WxH+X+Y of the centred image and a margin (24 real pixels), cut to the window (LOOK_WINDOW, its corner at 0,0).
look_crop_box() {
    local s=$LOOK_SCALE iw=${LOOK_IMAGE%x*} ih=${LOOK_IMAGE#*x} pad=${LOOK_PAD:-24}
    local x y w h
    read -r x y <<< "$(look_px 0 0)"
    x=$((x - pad)); y=$((y - pad)); w=$((iw * s + 2 * pad)); h=$((ih * s + 2 * pad))
    [ "$x" -ge 0 ] || { w=$((w + x)); x=0; }
    [ "$y" -ge 0 ] || { h=$((h + y)); y=0; }
    local ww hh
    ww=$(look_win_w); hh=$(look_win_h)
    [ $((x + w)) -le "$ww" ] || w=$((ww - x))
    [ $((y + h)) -le "$hh" ] || h=$((hh - y))
    echo "${w}x${h}+${x}+${y}"
}

# look_shot NAME: a shot named PREFIX-NAME; look_panel NAME: that shot and PREFIX-NAME-panel, the centred image cropped (LOOK_IMAGE).
# Each name goes in PREFIX-shots.txt, for the next look_init to clear.
look_listed() { echo "$1" >> "$SHOTS_LIST"; }
look_shot() { [ -z "${LOOK_FAILED:-}" ] || return 1; look_listed "$LOOK_PREFIX-$1"; $Q shot "$LOOK_PREFIX-$1" >/dev/null; }
look_panel() {
    look_shot "$1" || return 1
    look_listed "$LOOK_PREFIX-$1-panel"
    $Q crop "$LOOK_PREFIX-$1" "$(look_crop_box)" "$LOOK_PREFIX-$1-panel" >/dev/null
}

# look_open SCREEN[:STATE]: /vrphoto screen, the pointer put off the panel.
look_open() {
    local screen=${1%%:*} state=""
    [ "$1" = "$screen" ] || state=${1#*:}
    $Q cmd "/vrphoto screen $screen${state:+ $state}" >/dev/null
    look_sleep 3
    look_off
}

# look_close: Escape, and a wait for the screen to go.
look_close() { $Q key Escape; look_sleep 1.5; }

# look_facts LABEL [COMMAND...]: quick.sh gui and each command's chat reply into the facts file (default: /vrclient vanillakit).
look_facts() {
    local label=$1; shift
    { echo "== quick.sh gui, $label"; $Q gui 2>&1 | head -80; } >> "$FACTS"
    local c
    for c in "${@:-/vrclient vanillakit}"; do
        { echo "== $c, $label"; $Q cmd "$c"; } >> "$FACTS"
    done
}

# look_sheet NAME LABEL=FILE...: the cropped panels joined into $OUT/PREFIX-NAME.png, two to a row, each under its label. The files are
# names of shots (no folder, no .png).
look_sheet() {
    local name=$1; shift
    local args=() item font
    font=$(magick -list font 2>/dev/null | awk '/Font: (DejaVu-Sans|Liberation-Sans|Noto-Sans)$/ {print $2; exit}')
    for item in "$@"; do args+=(-label "${item%%=*}" "$OUT/${item#*=}.png"); done
    look_listed "$LOOK_PREFIX-$name"
    magick montage ${font:+-font "$font"} -pointsize 14 -background '#1b1b1f' -fill '#e0e0e0' "${args[@]}" \
        -tile "${LOOK_COLUMNS:-2}x" -geometry '+6+6' "$OUT/$LOOK_PREFIX-$name.png" && echo "$(cd "$OUT" && pwd)/$LOOK_PREFIX-$name.png"
}

# look_screens IW IH SCREEN[:STATE]...: each screen at every GUI scale of LOOK_SCALES (2 3), its panel cropped, the facts noted, all joined
# into one sheet ($OUT/PREFIX-sheet.png, a row a screen and a column a scale).
look_screens() {
    LOOK_IMAGE=$1x$2; shift 2
    local scale item tag items=()
    for item in "$@"; do
        for scale in ${LOOK_SCALES:-2 3}; do
            look_scale "$scale"
            tag=$(printf '%s' "$item" | tr ':' '-')-s$scale
            look_open "$item"
            look_panel "$tag"
            look_facts "$item, scale $scale"
            look_close
            items+=("$item, scale $scale=$LOOK_PREFIX-$tag-panel")
        done
    done
    LOOK_COLUMNS=$(printf '%s\n' ${LOOK_SCALES:-2 3} | wc -l) look_sheet sheet "${items[@]}"
}

# look_jei: JEI's overlay on or off for the next shots (ctrl+o).
look_jei() { $Q key ctrl+o; look_sleep 1.5; look_off; }

# look_select_all: ctrl+a in the text field that has focus (an anvil's name box, a search box); look_type TEXT replaces its text.
look_select_all() { $XT key ctrl+a; look_sleep 0.3; }
look_type() { look_select_all; $XT type "$1" 0.3; look_sleep 0.5; }

# A scene shot (n1215l-idea-look-scene-camera): for a look at what a block shows above or around it (a holo display, a readout pinned
# over it), not at its face. A look that stood low and close had Create's goggles panel over the scene and its arrow and label out of
# frame. look_scene NAME X Y Z [SIDE] stands LOOK_SCENE_BACK (3) blocks out from the block's centre on SIDE (south, north, east or west;
# south by default) and LOOK_SCENE_UP (2) above its bottom, aims at the point LOOK_SCENE_AIM (1.5) over its centre, hides the block panels
# (look_goggles off: Create's goggles panel and Jade's), shoots PREFIX-NAME and puts them back.

# look_scene_place X Y Z [SIDE]: "FX FY FZ AX AY AZ", where the feet stand and the point aimed at. Exit 1 on a bad side or a coordinate
# that is not a whole number.
look_scene_place() {
    local x=$1 y=$2 z=$3 side=${4:-south} dx=0 dz=0 c
    for c in "$x" "$y" "$z"; do [[ "$c" =~ ^-?[0-9]+$ ]] || { echo "look_scene: $c is not a block coordinate" >&2; return 1; }; done
    case "$side" in
        south) dz=1 ;; north) dz=-1 ;; east) dx=1 ;; west) dx=-1 ;;
        *) echo "look_scene: the side is south, north, east or west, not $side" >&2; return 1 ;;
    esac
    awk -v x="$x" -v y="$y" -v z="$z" -v dx="$dx" -v dz="$dz" -v back="${LOOK_SCENE_BACK:-3}" -v up="${LOOK_SCENE_UP:-2}" \
        -v aim="${LOOK_SCENE_AIM:-1.5}" 'BEGIN {
            cx = x + 0.5; cz = z + 0.5
            printf "%g %g %g %g %g %g\n", cx + dx * back, y + up, cz + dz * back, cx, y + 0.5 + aim, cz
        }'
}

# look_goggles off|on: the block panels hidden for a shot, or back: Create's goggles panel (create:goggle_info added to hud.hiddenLayers in
# the client config; NeoForge reads the file again as it changes; look_done puts the config back too, should a look stop between the two)
# and Jade's panel (the block's name, our goggles lines and the mod's name, top centre: the one seen over a holo look), by its show-overlay
# key, LOOK_JADE_KEY (KP_1, as the run folder's options.txt binds it; empty for none). Jade's key toggles, so "on" presses it again only
# after an "off" pressed it: the state before is back either way.
LOOK_CLIENT_TOML=${LOOK_CLIENT_TOML:-}
# Whether Jade's panel shows, by its saved config (LOOK_JADE_JSON, run/config/jade/jade.json): "displayTooltip" not false. Its key does
# nothing in a display mode other than TOGGLE, so then it says no too (nothing to press).
look_jade_shown() {
    local json=${LOOK_JADE_JSON:-$LOOK_ROOT/run/config/jade/jade.json}
    [ -f "$json" ] || return 0
    python3 -I -c '
import json, sys
general = json.load(open(sys.argv[1])).get("general", {})
sys.exit(0 if general.get("displayTooltip", True) and general.get("displayMode", "TOGGLE") == "TOGGLE" else 1)' "$json"
}

look_goggles() {
    local toml=${LOOK_CLIENT_TOML:-$LOOK_ROOT/run/config/void_reclaimer-client.toml}
    case "$1" in
        off)
            grep -q '^\s*hiddenLayers = \[' "$toml" 2>/dev/null \
                || { echo "look_goggles: no hiddenLayers line in $toml (start the client once first)" >&2; return 1; }
            [ -n "${LOOK_GOGGLES_KEPT:-}" ] || { cp -a "$toml" "$LOOK_TMP/goggles-toml" && LOOK_GOGGLES_KEPT=$toml; }
            # Jade's key is a toggle that saves its state to jade.json: pressed only while that says the panel shows, so a look that starts
            # with it hidden leaves it hidden (no file: Jade's default, shown).
            if [ -z "${LOOK_JADE_PRESSED:-}" ] && [ -n "${LOOK_JADE_KEY-KP_1}" ] && look_jade_shown; then
                $Q key "${LOOK_JADE_KEY-KP_1}"; LOOK_JADE_PRESSED=1
            fi
            sed -i \
                -e 's/^\(\s*hiddenLayers = \)\[\s*\]/\1["create:goggle_info"]/' \
                -e '/create:goggle_info/!s/^\(\s*hiddenLayers = \)\[/\1["create:goggle_info", /' "$toml"
            ;;
        on)
            if [ -n "${LOOK_JADE_PRESSED:-}" ]; then $Q key "${LOOK_JADE_KEY-KP_1}"; LOOK_JADE_PRESSED=""; fi
            [ -n "${LOOK_GOGGLES_KEPT:-}" ] || return 0
            cp -a "$LOOK_TMP/goggles-toml" "$LOOK_GOGGLES_KEPT"
            LOOK_GOGGLES_KEPT=""
            ;;
        *) echo "look_goggles: off or on, not $1" >&2; return 1 ;;
    esac
    look_sleep 2
}

# look_scene NAME X Y Z [SIDE]: the scene shot itself (see above). The tp aims from the eyes (`anchored eyes`), as a look by hand does.
look_scene() {
    local name=$1 place
    place=$(look_scene_place "$2" "$3" "$4" "${5:-south}") || return 1
    local fx fy fz ax ay az
    read -r fx fy fz ax ay az <<< "$place"
    $Q cmd "/execute anchored eyes run tp @s $fx $fy $fz facing $ax $ay $az" >/dev/null
    look_goggles off || return 1
    look_sleep 1
    look_shot "$name"
    look_goggles on
}

# look_place ITEM X Y Z [FACE]: ITEM (item components and all) set down by hand so that it lands at X Y Z, on the FACE side (up by default:
# standing on the block below it) of the block it is put against, through `debug use`. For blocks that join, turn or grow a second half as a
# player places them: /setblock skips that, so a look at six joined screens once showed six pictures (2026-12-25). Whole block coordinates,
# in the player's own dimension; the item needs a player who may build there. The hand is empty after. Exit 1, and a line saying why, on a
# bad face or coordinate and when the game says it was not used (the face is buried).
look_place() {
    local item=$1 x=$2 y=$3 z=$4 face=${5:-up} dx=0 dy=0 dz=0 c said
    for c in "$x" "$y" "$z"; do [[ "$c" =~ ^-?[0-9]+$ ]] || { echo "look_place: $c is not a block coordinate" >&2; return 1; }; done
    case "$face" in
        up) dy=-1 ;; down) dy=1 ;; south) dz=-1 ;; north) dz=1 ;; east) dx=-1 ;; west) dx=1 ;;
        *) echo "look_place: the face is up, down, north, south, east or west, not $face" >&2; return 1 ;;
    esac
    $Q cmd "/item replace entity @s weapon.mainhand with $item" >/dev/null
    said=$($Q cmd "/void_reclaimer debug use $((x + dx)) $((y + dy)) $((z + dz)) $face" 2>&1)
    $Q cmd "/item replace entity @s weapon.mainhand with minecraft:air" >/dev/null
    case "$said" in *"Not used"*) echo "look_place: $item at $x $y $z: $said" >&2; return 1 ;; esac
}

# look_done: the client stopped, then every kept file, the save and the window put back. Runs on exit; safe to call again. Exit 1 after a
# look_start that failed.
look_done() {
    trap - EXIT
    [ -n "${LOOK_TMP:-}" ] || return "${LOOK_FAILED:-0}"
    $Q stop >/dev/null 2>&1
    look_sleep 2
    local i
    for i in "${!LOOK_KEPT[@]}"; do cp -a "$LOOK_TMP/keep$i" "${LOOK_KEPT[$i]}"; done
    [ -z "${LOOK_JEI_MADE:-}" ] || rm -f "$LOOK_JEI_MADE"
    LOOK_JEI_MADE=""
    [ -z "${LOOK_GOGGLES_KEPT:-}" ] || cp -a "$LOOK_TMP/goggles-toml" "$LOOK_GOGGLES_KEPT"
    LOOK_GOGGLES_KEPT=""
    # Absolute paths: an exit trap can run after the caller's own cd.
    if [ -n "${LOOK_SAVE_KEPT:-}" ]; then
        rm -rf "$LOOK_ROOT/run/saves/$LOOK_SAVE" && cp -a "$LOOK_TMP/save" "$LOOK_ROOT/run/saves/$LOOK_SAVE"
    fi
    rm -rf "$LOOK_TMP"
    LOOK_TMP=""
    return "${LOOK_FAILED:-0}"
}

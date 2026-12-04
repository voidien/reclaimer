#!/usr/bin/env bash
# The shared pieces of a PR's look script (n1203u-idea-vk-look-lib, 2026-12-04): what the vanilla-kit look scripts each wrote out again.
# A look script is then a few lines, run in the branch's own worktree under tools/heavy.sh:
#
#   #!/usr/bin/env bash
#   source tools/client-test/look_lib.sh
#   look_init                       # the prefix is the branch name: every shot is build/client-shots/PREFIX-NAME.png
#   look_start                      # the client, survival with a Drone body, the inventory cleared
#   look_screens 176 166 vanilla_horse vanilla_horse:saddled   # each at GUI scale 2 and 3, panels cropped, one sheet
#   look_done
#
# or, for a plain list of /vrphoto screens, `tools/client-test/look.sh [options] SCREEN[:STATE]...`. Options come in the environment
# before look_init (look.sh sets them from its flags):
#   LOOK_PREFIX=NAME      the shots' prefix (default: the branch name, so two PRs never overwrite each other's shots)
#   LOOK_SAVE=WORLD       copy run/saves/WORLD aside now and put it back when the client has stopped (a look at a LIVE screen changes the save)
#   LOOK_KEEP="FILE ..."  copy these files aside and put them back at the end (a config a look edits)
#   LOOK_NOJEI=1          start with JEI's item list and bookmarks off (its config's overlaysEnabled, put back at the end)
#   LOOK_WINDOW=WxH       a smaller window than 1280x720 (it ends with the client)
#   LOOK_SCALES="2 3"     the GUI scales look_screens shoots
#   LOOK_FAST=1           no waits (the stub test of this file)
#   LOOK_Q, LOOK_XT, LOOK_OUT   the quick.sh to call, the xt.py command and the shot folder (the stub test)
# Everything a look needs from a screen's position is counted from the window (1280x720) and the GUI scale, as quick.sh gclick does.

LOOK_ROOT=${LOOK_ROOT:-$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)}
LOOK_SCALE=${LOOK_SCALE:-2}

# Waits, scaled to nothing under LOOK_FAST.
look_sleep() { [ -n "${LOOK_FAST:-}" ] || sleep "$1"; }

# look_init [PREFIX]: the checkout's root as the working folder, the names, the facts file, and look_done on exit.
look_init() {
    cd "$LOOK_ROOT" || return 1
    Q=${LOOK_Q:-tools/client-test/quick.sh}
    XT=${LOOK_XT:-python3 tools/client-test/xt.py}
    OUT=${LOOK_OUT:-build/client-shots}
    LOOK_PREFIX=${1:-${LOOK_PREFIX:-$(git branch --show-current 2>/dev/null)}}
    LOOK_PREFIX=$(printf '%s' "$LOOK_PREFIX" | tr 'A-Z/_' 'a-z--' | tr -cd 'a-z0-9-')
    [ -n "$LOOK_PREFIX" ] || { echo "look_init: no shot prefix: give one, or run on a branch" >&2; return 1; }
    mkdir -p "$OUT"
    # Last run's shots of this prefix go, so a sheet never holds a stale panel.
    rm -f "$OUT/$LOOK_PREFIX"-*.png
    FACTS="$OUT/$LOOK_PREFIX-facts.txt"
    : > "$FACTS"
    LOOK_TMP=$(mktemp -d)
    LOOK_KEPT=()
    LOOK_SAVE_KEPT=""
    if [ -n "${LOOK_SAVE:-}" ]; then
        [ -d "run/saves/$LOOK_SAVE" ] || { echo "look_init: no save run/saves/$LOOK_SAVE to copy aside" >&2; return 1; }
        cp -a "run/saves/$LOOK_SAVE" "$LOOK_TMP/save" || return 1
        LOOK_SAVE_KEPT=1
    fi
    for f in ${LOOK_KEEP:-}; do look_keep "$f"; done
    trap look_done EXIT
}

# look_keep FILE: copy a file aside, to be put back by look_done.
look_keep() {
    [ -f "$1" ] || return 0
    local n=${#LOOK_KEPT[@]}
    cp -a "$1" "$LOOK_TMP/keep$n" && LOOK_KEPT+=("$1")
}

# look_start: the client, then the usual setup: survival, a Drone body (locked inventory slots), a cleared inventory.
look_start() {
    local jei=run/config/jei/client/default/jei-client.ini
    if [ -n "${LOOK_NOJEI:-}" ] && [ -f "$jei" ]; then
        look_keep "$jei"
        sed -i 's/^\(\s*overlaysEnabled = \).*/\1false/' "$jei"
    fi
    $Q start || return 1
    look_sleep 15
    if [ -n "${LOOK_WINDOW:-}" ]; then look_window "$LOOK_WINDOW"; fi
    $Q cmd "/gamemode survival"
    $Q cmd "/void_reclaimer body preset @s drone"
    look_sleep 2
    $Q cmd "/clear @s"
}

# look_window WxH: the game's window a different size (the Xvfb screen is 1280x720, so only smaller); the corner stays put.
look_window() {
    local win
    win=$(xdotool search --onlyvisible --name 'Minecraft' 2>/dev/null | head -1)
    [ -n "$win" ] || { echo "look_window: no game window on :99" >&2; return 1; }
    DISPLAY=:99 xdotool windowsize "$win" "${1%x*}" "${1#*x}"
    look_sleep 2
}

# look_scale N: the GUI scale (quick.sh scale), remembered for the crops.
look_scale() { LOOK_SCALE=$1; $Q scale "$1"; look_sleep 3; }

# look_off: the pointer off any list row, so no tooltip covers the panel (a screen opened by /vrphoto screen puts it at the centre).
look_off() { $XT hover 1270 700; look_sleep 0.5; $XT move -5 -5; look_sleep 1; }

# look_px IX IY: the real pixel of a point of a screen's image (176 x 166 by default: LOOK_IMAGE=WxH) at the current scale, centred in the
# window as vanilla centres it (the GUI is the window over the scale, rounded up).
look_px() {
    local s=$LOOK_SCALE iw=${LOOK_IMAGE%x*} ih=${LOOK_IMAGE#*x}
    local gw=$(((1280 + s - 1) / s)) gh=$(((720 + s - 1) / s))
    echo $((((gw - iw) / 2 + $1) * s)) $((((gh - ih) / 2 + $2) * s))
}
LOOK_IMAGE=${LOOK_IMAGE:-176x166}

# look_crop_box: WxH+X+Y of the centred image and a margin (24 real pixels), cut to the window.
look_crop_box() {
    local s=$LOOK_SCALE iw=${LOOK_IMAGE%x*} ih=${LOOK_IMAGE#*x} pad=${LOOK_PAD:-24}
    local x y w h
    read -r x y <<< "$(look_px 0 0)"
    x=$((x - pad)); y=$((y - pad)); w=$((iw * s + 2 * pad)); h=$((ih * s + 2 * pad))
    [ "$x" -ge 0 ] || { w=$((w + x)); x=0; }
    [ "$y" -ge 0 ] || { h=$((h + y)); y=0; }
    [ $((x + w)) -le 1280 ] || w=$((1280 - x))
    [ $((y + h)) -le 720 ] || h=$((720 - y))
    echo "${w}x${h}+${x}+${y}"
}

# look_shot NAME: a shot named PREFIX-NAME; look_panel NAME: that shot and PREFIX-NAME-panel, the centred image cropped (LOOK_IMAGE).
look_shot() { $Q shot "$LOOK_PREFIX-$1" >/dev/null; }
look_panel() {
    look_shot "$1"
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

# look_done: the client stopped, then every kept file, the save and the window put back. Runs on exit; safe to call again.
look_done() {
    trap - EXIT
    [ -n "${LOOK_TMP:-}" ] || return 0
    $Q stop >/dev/null 2>&1
    look_sleep 2
    local i
    for i in "${!LOOK_KEPT[@]}"; do cp -a "$LOOK_TMP/keep$i" "${LOOK_KEPT[$i]}"; done
    if [ -n "${LOOK_SAVE_KEPT:-}" ]; then rm -rf "run/saves/$LOOK_SAVE" && cp -a "$LOOK_TMP/save" "run/saves/$LOOK_SAVE"; fi
    rm -rf "$LOOK_TMP"
    LOOK_TMP=""
}

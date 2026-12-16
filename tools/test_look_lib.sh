#!/usr/bin/env bash
# Tests tools/client-test/look_lib.sh and look.sh with a stand-in for quick.sh and xt.py: the calls they make, the shot prefix, the crop
# arithmetic, the save and the config put back, and the sheet. No game, no client, no Gradle.
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }

# A stand-in for a worktree: the library's own copy, a save, a config, a JEI config, and a quick.sh that notes its calls.
work=$tmp/work
mkdir -p "$work/tools/client-test" "$work/run/saves/vrtest" "$work/run/config/jei/client/default" "$work/shots"
cp tools/client-test/look_lib.sh tools/client-test/look.sh "$work/tools/client-test/"
git -C "$work" init -q -b my-branch 2>/dev/null
echo level > "$work/run/saves/vrtest/level.dat"
echo "screenOpacityPercent = 50" > "$work/run/config/client.toml"
printf '\toverlaysEnabled = true\n' > "$work/run/config/jei/client/default/jei-client.ini"
cat > "$work/quick.sh" <<'Q'
#!/usr/bin/env bash
cd "$LOOK_ROOT" || exit 1  # the real quick.sh runs from its checkout's root
echo "q $*" >> "$CALLS"
case "$1" in
    shot) magick -size 1280x720 xc:gray "$LOOK_OUT/$2.png" ;;
    crop) magick -size 200x100 xc:white "$LOOK_OUT/${4:-$2-crop}.png" ;;
    start) echo "saves: $(cat run/saves/vrtest/level.dat)" >> "$CALLS" ;;
    stop) echo level-changed > run/saves/vrtest/level.dat; echo "screenOpacityPercent = 0" > run/config/client.toml ;;
esac
Q
printf '#!/usr/bin/env bash\necho "xt $*" >> "$CALLS"\n' > "$work/xt.sh"
chmod +x "$work/quick.sh" "$work/xt.sh"
export CALLS=$tmp/calls LOOK_FAST=1 LOOK_ROOT=$work LOOK_Q=$work/quick.sh LOOK_XT=$work/xt.sh LOOK_OUT=$work/shots
: > "$CALLS"

# The prefix: the branch name by default, a given one cleaned, and none is refused.
prefix() { ( cd "$work" && source tools/client-test/look_lib.sh && look_init "$@" >/dev/null 2>&1; echo "$LOOK_PREFIX"; look_done ); }
check "the prefix is the branch name" "my-branch" "$(prefix)"
check "a given prefix is cleaned" "vkit-twin-2" "$(prefix 'VKit/Twin_2!')"
git -C "$work" checkout -q -b "feature/twin-sheet" 2>/dev/null
check "a slash in the branch is a dash" "feature-twin-sheet" "$(prefix)"

echo level > "$work/run/saves/vrtest/level.dat"; echo "screenOpacityPercent = 50" > "$work/run/config/client.toml"
# A whole look: the save and the config go back, JEI is started off and put back, every shot carries the prefix, the sheet is made.
: > "$CALLS"
rm -rf "$work/shots"; mkdir -p "$work/shots"; touch "$work/shots/other-keep.png" "$work/shots/lk-old.png" "$work/shots/lk-unlisted.png"; echo lk-old > "$work/shots/lk-shots.txt"
(
    cd "$work"
    export LOOK_SAVE=vrtest LOOK_KEEP=run/config/client.toml LOOK_NOJEI=1
    source tools/client-test/look_lib.sh
    look_init lk
    look_start
    jei=$(grep -c 'overlaysEnabled = false' run/config/jei/client/default/jei-client.ini)
    echo "$jei" > "$tmp/jei-during"
    look_screens 176 166 vanilla_horse vanilla_horse:saddled > "$tmp/sheet-out"
    look_select_all
    look_type "Anvil name"
    look_jei
    look_wait screen Anvil 5
    look_done
)
check "last run's shots of the prefix are cleared" "0" "$(ls "$work/shots" | grep -c '^lk-old')"
check "a shot the last run did not list stays" "1" "$(ls "$work/shots" | grep -c '^lk-unlisted')"
check "another prefix's shots stay" "1" "$(ls "$work/shots" | grep -c '^other-keep')"
check "the save is back after the client stopped" "level" "$(cat "$work/run/saves/vrtest/level.dat")"
check "the kept config is back" "screenOpacityPercent = 50" "$(cat "$work/run/config/client.toml")"
check "JEI was off while it ran" "1" "$(cat "$tmp/jei-during")"
check "JEI's config is back" "overlaysEnabled = true" "$(tr -d '\t' < "$work/run/config/jei/client/default/jei-client.ini")"
check "the sheet is there" "1" "$(ls "$work/shots" | grep -c '^lk-sheet.png$')"
check "the sheet has a column a scale (two panels wide)" "1" "$([ "$(magick identify -format '%w' "$work/shots/lk-sheet.png")" -gt 400 ] && echo 1 || echo 0)"
check "the sheet is the one printed" "$work/shots/lk-sheet.png" "$(tail -1 "$tmp/sheet-out")"
check "look_wait asks quick.sh wait" "1" "$(grep -c '^q wait screen Anvil 5$' "$CALLS")"
check "the panels were cropped under the prefix" "4" "$(grep -c '^q crop lk-vanilla_horse.*-panel$' "$CALLS")"
check "the saddled state is in the name" "2" "$(grep -c '^q shot lk-vanilla_horse-saddled-s' "$CALLS")"
check "the screens were opened with their state" "2" "$(grep -c '^q cmd /vrphoto screen vanilla_horse saddled$' "$CALLS")"
check "both scales, once for each screen" "2 2" "$(grep -c '^q scale 2$' "$CALLS") $(grep -c '^q scale 3$' "$CALLS" | head -1)"
check "the client stopped" "1" "$(grep -c '^q stop$' "$CALLS")"
check "the save was copied before the start" "saves: level" "$(grep '^saves:' "$CALLS")"
check "select-all comes before the typing" "xt key ctrl+a,xt key ctrl+a,xt type Anvil name 0.3" "$(grep -E '^xt (key ctrl\+a|type)' "$CALLS" | paste -sd,)"
check "the facts file has each screen" "4" "$(grep -c '^== quick.sh gui, vanilla_horse' "$work/shots/lk-facts.txt")"

# The crop box: the 176 x 166 image centred in 1280x720, 24 real pixels round it, cut to the window.
box() { ( cd "$work"; source tools/client-test/look_lib.sh; LOOK_SCALE=$1 LOOK_IMAGE=${2:-176x166}; look_crop_box ); }
check "crop box at scale 2 (the image from 464, 194)" "400x380+440+170" "$(box 2)"
check "crop box at scale 3 (the image from 375, 111)" "576x546+351+87" "$(box 3)"
check "a wide image is cut to the window" "1280x720+0+0" "$(box 2 640x360)"
px() { ( cd "$work"; source tools/client-test/look_lib.sh; LOOK_SCALE=$1 look_px "$2" "$3" ); }
check "a point of the image, scale 2" "480 210" "$(px 2 8 8)"
check "a point of the image, scale 3" "399 135" "$(px 3 8 8)"

# A window smaller than 1280x720 (LOOK_WINDOW): the GUI is centred in it, so the points and the crops follow it.
wbox() { ( cd "$work"; source tools/client-test/look_lib.sh; LOOK_WINDOW=$1 LOOK_SCALE=$2 LOOK_IMAGE=176x166; look_crop_box ); }
check "crop box in an 800x600 window at scale 2 (the image from 224, 134)" "400x380+200+110" "$(wbox 800x600 2)"
check "crop box in an 800x600 window at scale 3 (the image from 135, 51)" "576x546+111+27" "$(wbox 800x600 3)"
check "a crop box is cut to a small window" "400x300+0+0" "$(wbox 400x300 2)"
wpx() { ( cd "$work"; source tools/client-test/look_lib.sh; LOOK_WINDOW=$1 LOOK_SCALE=$2 look_px 8 8 ); }
check "a point of the image in an 800x600 window, scale 2" "240 150" "$(wpx 800x600 2)"
check "a point of the image in a 1024x600 window, scale 3 (GUI 342x200)" "273 75" "$(wpx 1024x600 3)"
check "with no LOOK_WINDOW the window is 1280x720" "480 210" "$(wpx '' 2)"

# --window: xdotool is asked on :99 whatever the caller's DISPLAY, and a failed resize stops the look before its first command.
cat > "$work/xdotool" <<'X'
#!/usr/bin/env bash
echo "xd DISPLAY=${DISPLAY:-none} $*" >> "$CALLS"
case "$1" in search) [ -n "${XD_NOWIN:-}" ] || echo 4242 ;; windowsize) [ -z "${XD_FAIL:-}" ] ;; esac
X
chmod +x "$work/xdotool"
winlook() { ( cd "$work"; export LOOK_XDOTOOL=$work/xdotool LOOK_WINDOW=$1; source tools/client-test/look_lib.sh; look_init lkw >/dev/null; look_start 2>/dev/null; echo "start=$?"; look_done ); }
: > "$CALLS"; ( unset DISPLAY; winlook 800x600 ) > "$tmp/win-out"
check "the window is searched for on :99 with no DISPLAY" "1" "$(grep -c '^xd DISPLAY=:99 search ' "$CALLS")"
check "the resize goes to :99 with the found window" "1" "$(grep -c '^xd DISPLAY=:99 windowsize 4242 800 600$' "$CALLS")"
check "a resized look goes on" "start=0" "$(cat "$tmp/win-out")"
: > "$CALLS"; ( export DISPLAY=:0; winlook 800x600 ) > /dev/null
check "a desktop DISPLAY is not searched" "0" "$(grep -c '^xd DISPLAY=:0' "$CALLS")"
: > "$CALLS"; ( export XD_NOWIN=1; winlook 800x600 ) > "$tmp/win-out"
check "no window: look_start fails" "start=1" "$(cat "$tmp/win-out")"
check "no window: nothing is typed into the game" "0" "$(grep -c '^q cmd' "$CALLS")"
: > "$CALLS"; ( export XD_FAIL=1; winlook 800x600 ) > "$tmp/win-out"
check "a failed resize: look_start fails" "start=1" "$(cat "$tmp/win-out")"
check "a failed resize: nothing is typed into the game" "0" "$(grep -c '^q cmd' "$CALLS")"
: > "$CALLS"; winlook 1920x1080 > "$tmp/win-out"
check "a window bigger than the screen is refused" "start=1 0" "$(cat "$tmp/win-out") $(grep -c '^xd ' "$CALLS")"
: > "$CALLS"; ( unset LOOK_WINDOW; cd "$work"; export LOOK_XDOTOOL=$work/xdotool; source tools/client-test/look_lib.sh; look_init lkw >/dev/null; look_off; look_done )
check "the pointer is put off in the full window" "1" "$(grep -c '^xt hover 1270 700$' "$CALLS")"
: > "$CALLS"; ( cd "$work"; export LOOK_WINDOW=800x600; source tools/client-test/look_lib.sh; look_init lkw >/dev/null; look_off; look_done )
check "the pointer is put off inside a small window" "1" "$(grep -c '^xt hover 790 580$' "$CALLS")"

# Two prefixes, one the start of the other: a look clears only its own last shots, not those of twin-sheet.
rm -rf "$work/shots"; mkdir -p "$work/shots"
( cd "$work"; source tools/client-test/look_lib.sh; look_init twin-sheet >/dev/null; look_panel a; look_done )
( cd "$work"; source tools/client-test/look_lib.sh; look_init twin >/dev/null; look_panel b; look_done )
check "the other prefix's shots are there after the first look" "2" "$(ls "$work/shots" | grep -c '^twin-sheet-a')"
( cd "$work"; source tools/client-test/look_lib.sh; look_init twin >/dev/null; look_done )
check "a look of twin leaves twin-sheet's shots" "2" "$(ls "$work/shots" | grep -c '^twin-sheet-a')"
check "a look of twin clears its own last shots" "0" "$(ls "$work/shots" | grep -c '^twin-b')"

# look_done puts things back under LOOK_ROOT even when the caller has gone to another folder (an exit trap runs wherever it is).
echo level > "$work/run/saves/vrtest/level.dat"; echo "screenOpacityPercent = 50" > "$work/run/config/client.toml"
mkdir -p "$tmp/elsewhere/run/saves/vrtest" "$tmp/elsewhere/run/config"
(
    cd "$work"
    export LOOK_SAVE=vrtest LOOK_KEEP=run/config/client.toml
    source tools/client-test/look_lib.sh
    look_init lkd >/dev/null
    cd "$tmp/elsewhere"
    look_done
)
check "after a cd the save is back under LOOK_ROOT" "level" "$(cat "$work/run/saves/vrtest/level.dat")"
check "after a cd the kept config is back under LOOK_ROOT" "screenOpacityPercent = 50" "$(cat "$work/run/config/client.toml")"
check "after a cd nothing is written in the other folder" "0" "$(find "$tmp/elsewhere" -type f | wc -l)"

check "quick.sh and xt.py are called by absolute paths (look_done may run after a cd)" "/ /" "$( ( cd "$work"; unset LOOK_Q LOOK_XT; source tools/client-test/look_lib.sh; look_init lkq >/dev/null; printf '%.1s %.1s' "$Q" "${XT#python3 }"; LOOK_TMP="" ) )"

# look.sh: a call with no screen, and a bad option, are refused; one with screens runs the library.
"$work/tools/client-test/look.sh" 2>/dev/null; check "look.sh with no screen is refused" 2 $?
"$work/tools/client-test/look.sh" --nope x 2>/dev/null; check "look.sh with a bad option is refused" 2 $?
: > "$CALLS"; rm -rf "$work/shots"; mkdir -p "$work/shots"
"$work/tools/client-test/look.sh" --prefix lk2 --scales 2 --image 176x166 vanilla_donkey >/dev/null 2>&1; check "look.sh runs" 0 $?
check "look.sh made its sheet under its prefix" "1" "$(ls "$work/shots" | grep -c '^lk2-sheet.png$')"
check "look.sh set the scales" "0" "$(grep -c '^q scale 3$' "$CALLS")"

[ "$fails" -eq 0 ] && echo "all look_lib tests passed"
exit "$fails"

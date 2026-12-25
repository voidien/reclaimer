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
    cmd) case "$2" in *"debug use"*) [ -z "${STUB_USE:-}" ] || echo "$STUB_USE" ;; esac ;;
    shot) magick -size 1280x720 xc:gray "$LOOK_OUT/$2.png" ;;
    crop) magick -size 200x100 xc:white "$LOOK_OUT/${4:-$2-crop}.png" ;;
    start) echo "saves: $(cat run/saves/vrtest/level.dat)" >> "$CALLS" ;;
    stop) echo level-changed > run/saves/vrtest/level.dat; echo "screenOpacityPercent = 0" > run/config/client.toml ;;
esac
Q
printf '#!/usr/bin/env bash\necho "xt $*" >> "$CALLS"\n' > "$work/xt.sh"
chmod +x "$work/quick.sh" "$work/xt.sh"
export STUB_USE=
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
    look_wait chat "Built test scene" 7
    look_wait chat --since 12 "Built" 3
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
check "look_start clears what earlier looks left" "1" "$(grep -c '^q leftovers 48$' "$CALLS")"
check "it clears once the client is up" "0" "$(sed '/^q start/,$d' "$CALLS" | grep -c leftovers)"
left() { : > "$tmp/left"; ( cd "$work"; export CALLS=$tmp/left; [ -z "$1" ] || export LOOK_LEFTOVERS=$1; source tools/client-test/look_lib.sh; look_init lkl; look_clear $2; look_done ) > /dev/null 2>&1; grep -c "^q leftovers $3\$" "$tmp/left"; }
check "look_clear takes a radius" "1" "$(left '' 90 90)"
check "LOOK_LEFTOVERS=list only says" "1" "$(left list '' '48 list')"
check "LOOK_LEFTOVERS=keep leaves them" "0" "$(left keep '' '.*')"
check "look_wait chat counts from the last cmd" "1" "$(grep -c '^q wait chat --since-cmd Built test scene 7$' "$CALLS")"
check "look_wait chat keeps a --since given" "1" "$(grep -c '^q wait chat --since 12 Built 3$' "$CALLS")"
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

# A client that does not start: a script that goes on all the same takes no shot, puts everything back and ends with 1.
cat > "$work/no-start.sh" <<'Q'
#!/usr/bin/env bash
[ "$1" != start ] || { echo "q start" >> "$CALLS"; exit 1; }
exec "$LOOK_ROOT/quick.sh" "$@"
Q
chmod +x "$work/no-start.sh"
nostart() { ( cd "$work"; export LOOK_Q=$work/no-start.sh LOOK_KEEP=run/config/client.toml; source tools/client-test/look_lib.sh; look_init lkf; look_start; look_shot a; look_panel b; look_done ) > "$tmp/nostart-out" 2>&1; }
echo "screenOpacityPercent = 50" > "$work/run/config/client.toml"
: > "$CALLS"; nostart; check "no client: the look fails though its script goes on" "1" "$?"
check "no client: no shot is taken" "0" "$(grep -c '^q shot\|^q crop' "$CALLS")"
check "no client: it says why" "1" "$(grep -c 'the client did not start' "$tmp/nostart-out")"
check "no client: the kept config is back" "screenOpacityPercent = 50" "$(cat "$work/run/config/client.toml")"
( cd "$work"; source tools/client-test/look_lib.sh; look_init lkf >/dev/null; look_start >/dev/null 2>&1; look_shot a; look_done ); check "a client that starts: the look passes" "0" "$?"

# Two prefixes, one the start of the other: a look clears only its own last shots, not those of twin-sheet.
rm -rf "$work/shots"; mkdir -p "$work/shots"
( cd "$work"; source tools/client-test/look_lib.sh; look_init twin-sheet >/dev/null; look_panel a; look_done )
( cd "$work"; source tools/client-test/look_lib.sh; look_init twin >/dev/null; look_panel b; look_done )
check "the other prefix's shots are there after the first look" "2" "$(ls "$work/shots" | grep -c '^twin-sheet-a')"
( cd "$work"; source tools/client-test/look_lib.sh; look_init twin >/dev/null; look_done )
check "a look of twin leaves twin-sheet's shots" "2" "$(ls "$work/shots" | grep -c '^twin-sheet-a')"
check "a look of twin clears its own last shots" "0" "$(ls "$work/shots" | grep -c '^twin-b')"

# A worktree whose client never ran has no JEI config: LOOK_NOJEI makes one with the list off, and look_done takes it away.
mv "$work/run/config/jei" "$tmp/jei-aside"
( cd "$work"; export LOOK_NOJEI=1; source tools/client-test/look_lib.sh; look_init lkj >/dev/null; look_start >/dev/null 2>&1
  grep -c 'overlaysEnabled = false' run/config/jei/client/default/jei-client.ini > "$tmp/jei-made" 2>/dev/null; look_done )
check "no JEI config yet: its list is off all the same" "1" "$(cat "$tmp/jei-made")"
check "and the made config is gone again" "no" "$([ -f "$work/run/config/jei/client/default/jei-client.ini" ] && echo yes || echo no)"
rm -rf "$work/run/config/jei"; mv "$tmp/jei-aside" "$work/run/config/jei"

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

# A scene shot (look-scene-camera): where it stands and aims, the tp it sends, the goggles panel hidden only for the shot.
place() { ( cd "$work"; source tools/client-test/look_lib.sh; look_scene_place "$@" 2>/dev/null; echo "rc=$?" ) | paste -sd' '; }
check "a scene shot stands 3 south and 2 up, aimed 1.5 over the centre" "10.5 66 -1.5 10.5 66 -4.5 rc=0" "$(place 10 64 -5)"
check "from the north" "0.5 2 -2.5 0.5 2 0.5 rc=0" "$(place 0 0 0 north)"
check "from the east" "3.5 2 0.5 0.5 2 0.5 rc=0" "$(place 0 0 0 east)"
check "from the west" "-2.5 2 0.5 0.5 2 0.5 rc=0" "$(place 0 0 0 west)"
check "the distances are set by LOOK_SCENE_*" "0.5 4 5.5 0.5 3.5 0.5 rc=0" "$(LOOK_SCENE_BACK=5 LOOK_SCENE_UP=4 LOOK_SCENE_AIM=3 place 0 0 0)"
check "a bad side is refused" "rc=1" "$(place 0 0 0 up)"
check "a coordinate with a ~ is refused" "rc=1" "$(place '~' 0 0)"
toml=$work/run/config/void_reclaimer-client.toml
for start in '[]' '["dust_meter"]'; do
    printf '[hud]\n\thiddenLayers = %s\n\tgogglesAtHelm = false\n' "$start" > "$toml"
    cp "$toml" "$tmp/toml-before"
    : > "$CALLS"
    (
        cd "$work"
        source tools/client-test/look_lib.sh
        look_init lks >/dev/null
        # The quick.sh stand-in notes the config's hiddenLayers line as each shot is taken.
        look_shot() { grep hiddenLayers "$toml" | tr -d '\t' > "$tmp/during"; echo "q shot $LOOK_PREFIX-$1" >> "$CALLS"; }
        look_scene holo 10 64 -5
        echo "rc=$?" > "$tmp/scene-rc"
        look_done
    )
    check "a scene shot ran ($start)" "rc=0" "$(cat "$tmp/scene-rc")"
    check "the tp aims from the eyes at the scene ($start)" "q cmd /execute anchored eyes run tp @s 10.5 66 -1.5 facing 10.5 66 -4.5" "$(grep '^q cmd' "$CALLS")"
    case "$start" in '[]') want='["create:goggle_info"]' ;; *) want='["create:goggle_info", "dust_meter"]' ;; esac
    check "the goggles panel was hidden for the shot, the list kept ($start)" "hiddenLayers = $want" "$(cat "$tmp/during")"
    check "the config is back after the shot ($start)" "same" "$(cmp -s "$toml" "$tmp/toml-before" && echo same)"
    check "the shot has the prefix ($start)" "1" "$(grep -c '^q shot lks-holo$' "$CALLS")"
    check "Jade's panel is toggled off for the shot and back ($start)" "q key KP_1,q shot lks-holo,q key KP_1" "$(grep -E '^q (key|shot)' "$CALLS" | paste -sd,)"
done
# The config goes back at look_done when a look stops with the goggles off.
printf '[hud]\n\thiddenLayers = []\n' > "$toml"
: > "$CALLS"
( cd "$work"; source tools/client-test/look_lib.sh; look_init lks >/dev/null; look_goggles off; look_goggles off; grep -c goggle_info "$toml" > "$tmp/twice"; look_done )
check "twice off names the layer once" "1" "$(cat "$tmp/twice")"
check "twice off presses Jade's key once" "1" "$(grep -c '^q key KP_1$' "$CALLS")"
: > "$CALLS"
( cd "$work"; export LOOK_JADE_KEY=; source tools/client-test/look_lib.sh; look_init lks >/dev/null; look_goggles off; look_goggles on; look_done )
check "an empty LOOK_JADE_KEY presses nothing" "0" "$(grep -c '^q key' "$CALLS")"
check "look_done puts a config left with the goggles off back" "hiddenLayers = []" "$(grep hiddenLayers "$toml" | tr -d '\t')"
printf '[hud]\n' > "$toml"
( cd "$work"; source tools/client-test/look_lib.sh; look_init lks >/dev/null; : > "$CALLS"; look_scene holo 0 0 0 2>/dev/null; echo "rc=$?" > "$tmp/scene-rc"; look_done )
check "no hiddenLayers line: the scene shot fails without a shot" "rc=1 0" "$(cat "$tmp/scene-rc") $(grep -c '^q shot' "$CALLS")"
rm -f "$toml"

# look_place: the item in the hand, the click on the neighbour the block stands against, the hand empty again.
place() { : > "$CALLS"; ( cd "$work"; source tools/client-test/look_lib.sh; look_init lkh >/dev/null; : > "$CALLS"; look_place "$@" 2>"$tmp/place-err"; echo "rc=$?" > "$tmp/place-rc"; look_done ); }
H="q cmd /item replace entity @s weapon.mainhand with"
while read -r face at; do
    place void_reclaimer:wall_screen 10 64 -5 $face
    check "a block on the $face face is clicked at $at" "$H void_reclaimer:wall_screen|q cmd /void_reclaimer debug use ${at//,/ } $face|$H minecraft:air" "$(grep '^q cmd' "$CALLS" | paste -sd'|')"
done <<< "up 10,63,-5
down 10,65,-5
south 10,64,-6
north 10,64,-4
east 9,64,-5
west 11,64,-5"
place void_reclaimer:stool 1 2 3
check "no face stands it on the block below" "1 rc=0" "$(grep -c 'debug use 1 1 3 up$' "$CALLS") $(cat "$tmp/place-rc")"
STUB_USE="Not used: the up face of Stone at 1 1 3 is buried" place void_reclaimer:stool 1 2 3
check "a refused use fails and says why" "rc=1 1" "$(cat "$tmp/place-rc") $(grep -c 'is buried' "$tmp/place-err")"
place void_reclaimer:stool 1 2 3 sideways
check "a bad face is refused before any command" "rc=1 0" "$(cat "$tmp/place-rc") $(grep -c '^q cmd' "$CALLS")"
place void_reclaimer:stool 1 2.5 3
check "a broken coordinate is refused before any command" "rc=1 0" "$(cat "$tmp/place-rc") $(grep -c '^q cmd' "$CALLS")"

# look.sh: a call with no screen, and a bad option, are refused; one with screens runs the library.
"$work/tools/client-test/look.sh" 2>/dev/null; check "look.sh with no screen is refused" 2 $?
"$work/tools/client-test/look.sh" --nope x 2>/dev/null; check "look.sh with a bad option is refused" 2 $?
: > "$CALLS"; rm -rf "$work/shots"; mkdir -p "$work/shots"
"$work/tools/client-test/look.sh" --prefix lk2 --scales 2 --image 176x166 vanilla_donkey >/dev/null 2>&1; check "look.sh runs" 0 $?
check "look.sh made its sheet under its prefix" "1" "$(ls "$work/shots" | grep -c '^lk2-sheet.png$')"
check "look.sh set the scales" "0" "$(grep -c '^q scale 3$' "$CALLS")"

# LOOK_WORLD: the client plays in a copy of the pinned world, and the checkout's own save is back after.
echo level > "$work/run/saves/vrtest/level.dat"
mkdir -p "$tmp/pinned" && echo pinned > "$tmp/pinned/level.dat" && echo lock > "$tmp/pinned/session.lock"
: > "$CALLS"
( cd "$work"; export LOOK_SAVE=vrtest LOOK_WORLD=$tmp/pinned; source tools/client-test/look_lib.sh; look_init lkp >/dev/null; look_start; look_done )
check "LOOK_WORLD: the client starts in the pinned world" "1" "$(grep -c '^saves: pinned$' "$CALLS")"
check "LOOK_WORLD: the checkout's own save is back after" "level" "$(cat "$work/run/saves/vrtest/level.dat")"
check "LOOK_WORLD: the pinned world is left as it was" "pinned" "$(cat "$tmp/pinned/level.dat")"
check "LOOK_WORLD without LOOK_SAVE is refused" "1" "$( ( cd "$work"; unset LOOK_SAVE; export LOOK_WORLD=$tmp/pinned; source tools/client-test/look_lib.sh; look_init lkp2 >/dev/null 2>&1; echo $? ) )"

[ "$fails" -eq 0 ] && echo "all look_lib tests passed"
exit "$fails"

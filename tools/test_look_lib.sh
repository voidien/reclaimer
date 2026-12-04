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
rm -rf "$work/shots"; mkdir -p "$work/shots"; touch "$work/shots/other-keep.png" "$work/shots/lk-old.png"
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
    look_done
)
check "last run's shots of the prefix are cleared" "0" "$(ls "$work/shots" | grep -c '^lk-old')"
check "another prefix's shots stay" "1" "$(ls "$work/shots" | grep -c '^other-keep')"
check "the save is back after the client stopped" "level" "$(cat "$work/run/saves/vrtest/level.dat")"
check "the kept config is back" "screenOpacityPercent = 50" "$(cat "$work/run/config/client.toml")"
check "JEI was off while it ran" "1" "$(cat "$tmp/jei-during")"
check "JEI's config is back" "overlaysEnabled = true" "$(tr -d '\t' < "$work/run/config/jei/client/default/jei-client.ini")"
check "the sheet is there" "1" "$(ls "$work/shots" | grep -c '^lk-sheet.png$')"
check "the sheet has a column a scale (two panels wide)" "1" "$([ "$(magick identify -format '%w' "$work/shots/lk-sheet.png")" -gt 400 ] && echo 1 || echo 0)"
check "the sheet is the one printed" "$work/shots/lk-sheet.png" "$(tail -1 "$tmp/sheet-out")"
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

# look.sh: a call with no screen, and a bad option, are refused; one with screens runs the library.
"$work/tools/client-test/look.sh" 2>/dev/null; check "look.sh with no screen is refused" 2 $?
"$work/tools/client-test/look.sh" --nope x 2>/dev/null; check "look.sh with a bad option is refused" 2 $?
: > "$CALLS"; rm -rf "$work/shots"; mkdir -p "$work/shots"
"$work/tools/client-test/look.sh" --prefix lk2 --scales 2 --image 176x166 vanilla_donkey >/dev/null 2>&1; check "look.sh runs" 0 $?
check "look.sh made its sheet under its prefix" "1" "$(ls "$work/shots" | grep -c '^lk2-sheet.png$')"
check "look.sh set the scales" "0" "$(grep -c '^q scale 3$' "$CALLS")"

[ "$fails" -eq 0 ] && echo "all look_lib tests passed"
exit "$fails"

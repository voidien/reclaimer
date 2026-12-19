#!/usr/bin/env bash
# A look at /vrphoto screens with the shared look library (tools/client-test/look_lib.sh): each screen at GUI scale 2 and 3, its panel
# cropped, joined into one sheet build/client-shots/PREFIX-sheet.png, with the facts in PREFIX-facts.txt. Run it in the branch's worktree
# under tools/heavy.sh, with no client running (it starts and stops its own):
#
#   tools/heavy.sh tools/client-test/look.sh [--prefix P] [--image WxH] [--nojei] [--save WORLD] [--scales "2 3"] [--window WxH] [--gpu] SCREEN[:STATE]...
#   tools/heavy.sh tools/client-test/look.sh --image 176x166 vanilla_horse vanilla_horse:saddled
#
# --image is the screen's image in GUI pixels (176x166 for most), to crop the panel; --prefix defaults to the branch name; --gpu draws on the
# graphics card (VR_GPU=1) instead of llvmpipe.
set -u
cd "$(dirname "$0")/../.." || exit 1
image=176x166
screens=()
while [ $# -gt 0 ]; do
    case "$1" in
        --prefix) LOOK_PREFIX=${2:?--prefix needs a name}; export LOOK_PREFIX; shift ;;
        --image) image=${2:?--image needs WxH}; shift ;;
        --nojei) export LOOK_NOJEI=1 ;;
        --save) export LOOK_SAVE=${2:?--save needs a world}; shift ;;
        --scales) export LOOK_SCALES=${2:?--scales needs a list}; shift ;;
        --window) export LOOK_WINDOW=${2:?--window needs WxH}; shift ;;
        --gpu) export VR_GPU=1 ;;
        -h|--help) sed -n '2,11p' "$0"; exit 0 ;;
        -*) echo "look.sh: no option $1 (see --help)" >&2; exit 2 ;;
        *) screens+=("$1") ;;
    esac
    shift
done
[ ${#screens[@]} -gt 0 ] || { echo "usage: tools/client-test/look.sh [options] SCREEN[:STATE]..." >&2; exit 2; }
# shellcheck source=look_lib.sh
source tools/client-test/look_lib.sh
look_init || exit 1
look_start || exit 1
look_screens "${image%x*}" "${image#*x}" "${screens[@]}"
echo "facts: $LOOK_ROOT/$FACTS"

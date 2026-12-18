#!/usr/bin/env bash
# One file's before and after in the running test client, measured where the player stands (framecost-ab, n1202a-framecost-ab-swap):
#
#   tools/client-test/ab.sh FILE REF N [PATTERN] [FRAMES]
#
# puts REF's copy of FILE (a Java file under src/main/java this checkout changed from REF) into the checkout, `quick.sh swap`s it in,
# lets it settle and takes `quick.sh framecost FRAMES` (300); then this checkout's copy, the same; N rounds, the side that goes first
# alternating. Prints each round's whole frame, the game's drawing, ours and the rows matching PATTERN (a Python regular expression;
# FILE's class name by default, which names its own rows: "HoloProjectorRenderer"), then each row's median, its mean ± spread on
# both sides, the change and whether it is clear of the noise (Welch's t, 95%). FILE is put back and swapped back in whatever happens,
# Ctrl-C included. It is tools/client-test/ab_swap.py's `here` mode for one file; its other options (`--jitter`) go through that.
set -u
cd "$(dirname "$0")/../.."
if [ $# -lt 3 ] || [ $# -gt 5 ] || ! [[ "$3" =~ ^[1-9][0-9]*$ ]] || ! [[ "${5:-300}" =~ ^[1-9][0-9]*$ ]]; then
    echo "usage: tools/client-test/ab.sh FILE REF N [PATTERN] [FRAMES]   (N rounds a side, FRAMES 300)" >&2
    exit 2
fi
file=$1
class=$(basename "$file" .java)
exec python3 tools/client-test/ab_swap.py here "${4:-$class}" --file "$file" --base "$2" --rounds "$3" --frames "${5:-300}"

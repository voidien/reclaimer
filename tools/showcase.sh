#!/usr/bin/env bash
# Builds the showcase world in the headless client and photographs every exhibit, for a look at all of it at once
# (docs/showcase/README.md). It holds the machine's heavy-job lock for the whole run (tools/heavy.sh), as the client is one.
#
#   tools/showcase.sh [--fresh|--no-build] [all|<wing>|<exhibit>]
#
# --no-build photographs the world as it stands, without building it again.
# --fresh starts a new world vrshowcase from vrtest's settings (tools/client-test/fresh_world.py: survival, a new player, nothing
# generated); without it the world run/saves/vrshowcase is built again in place.
# Writes build/showcase/<id>.png and .txt for every exhibit, build/showcase/index.png (all of them on one sheet) and
# build/showcase/report.txt (what the builder and the tour said). The world stays in run/saves/vrshowcase to play.
set -u
cd "$(dirname "$0")/.."
fresh=0
build=1
case "${1:-}" in
    --fresh) fresh=1; shift ;;
    --no-build) build=0; shift ;;
esac
target=${1:-all}
world=vrshowcase
out=build/showcase
quick=tools/client-test/quick.sh
log=build/client-test.log

exec 9>/tmp/void-reclaimer-heavy.lock
flock 9
# The client takes the whole machine: tools/heavy.sh's second slot too (heavy-two-slots), taken after the first, in heavy.sh's order.
exec 7>/tmp/void-reclaimer-heavy.lock.2
flock 7
while pgrep -f "[a]nvil/gradle/wrapper" >/dev/null; do echo "showcase.sh: waiting for the Android build" >&2; sleep 15; done

if [ "$fresh" = 1 ] || [ ! -d "run/saves/$world" ]; then
    rm -rf "run/saves/$world"
    python3 -I tools/client-test/fresh_world.py "$world" || exit 1
fi
mkdir -p "$out"
rm -f "$out"/*.png "$out"/*.txt

say() { "$quick" cmd "$1" 9>&- </dev/null; }

"$quick" start "$world" 9>&- || exit 1
trap '"$quick" stop 9>&- >/dev/null 2>&1' EXIT
if [ "$build" = 1 ]; then
    {
        echo "== build $target"
        say "/void_reclaimer showcase build $target"
    } >> "$out/report.txt"
    # Wait for the builder: up to 30 minutes, asking every 10 seconds.
    for _ in $(seq 1 180); do
        sleep 10
        state=$(say "/void_reclaimer showcase list" | grep -a 'Showcase builder:' | tail -1)
        echo "$state"
        case "$state" in *idle*) break ;; esac
    done
fi
mark=$(stat -c %s "$log")
say "/void_reclaimer showcase list" > /dev/null
sleep 1
tail -c +"$((mark + 1))" "$log" | grep -a '\[CHAT\]' | sed 's/.*\[CHAT\] //' | grep -av '^Showcase builder' > "$out/list.txt"
grep -a 'Showcase: \(Built\|Could not\)' "$log" | sed 's/.*\[CHAT\] //' >> "$out/report.txt"

# Every exhibit the list names, in order: go there, let it render, photograph it from its view with the photo camera, so
# the player's own body is out of the picture.
while read -r _ line; do
    id=${line%%:*}
    view=$(echo "$line" | sed -n 's/.*, view //p')
    mark=$(stat -c %s "$log")
    {
        echo "== $id"
        say "/void_reclaimer showcase tour $id"
    } >> "$out/report.txt"
    sleep 4
    # The tour logs the view it framed round what the exhibit built; the list's is only where it would be.
    framed=$(tail -c +"$((mark + 1))" "$log" | grep -a "Showcase view $id:" | tail -1 | sed 's/.*Showcase view [a-z0-9_]*: //')
    [ -n "$framed" ] && view=$framed
    [ -n "$view" ] && say "/vrphoto at $view 70" > /dev/null
    sleep 1
    say "/vrphoto shot showcase_$id" > /dev/null
    for _ in $(seq 1 20); do
        [ -f "run/screenshots/showcase_$id.png" ] && break
        sleep 0.5
    done
    cp "run/screenshots/showcase_$id.png" "$out/$id.png" 2>/dev/null || echo "no photo of $id" >> "$out/report.txt"
    cp "run/screenshots/showcase_$id.txt" "$out/$id.txt" 2>/dev/null || true
    rm -f "run/screenshots/showcase_$id.png" "run/screenshots/showcase_$id.txt"
    say "/vrphoto exit" > /dev/null
done < "$out/list.txt"

python3 -I - "$out" <<'EOF'
import os, sys
from PIL import Image, ImageDraw
out = sys.argv[1]
shots = sorted(f for f in os.listdir(out) if f.endswith('.png') and f != 'index.png')
if not shots:
    sys.exit(0)
w, h, cols = 320, 180, 4
rows = (len(shots) + cols - 1) // cols
sheet = Image.new('RGB', (w * cols, (h + 18) * rows), (20, 20, 24))
draw = ImageDraw.Draw(sheet)
for i, name in enumerate(shots):
    x, y = (i % cols) * w, (i // cols) * (h + 18)
    sheet.paste(Image.open(os.path.join(out, name)).convert('RGB').resize((w, h)), (x, y))
    draw.text((x + 4, y + h + 2), name[:-4], fill=(255, 220, 80))
sheet.save(os.path.join(out, 'index.png'))
print(f"{len(shots)} exhibits on {out}/index.png")
EOF
grep -ac 'Could not build' "$out/report.txt" | xargs -I{} echo "{} exhibits failed to build (see $out/report.txt)"

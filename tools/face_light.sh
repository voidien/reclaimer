#!/usr/bin/env bash
# face_light.sh [NAME]: draws the shapes our code makes with Sodium's light, no client, into build/face-light, and names each side that would be black or
# is the wrong way round. NAME is a glob over plate/SHAPE/FACING/HALF, window/SHAPE/FACING/HALF, dome/WIDTH/UP and tube/KIND_WIDTH/TURN
# ("dome/9/up", "plate/slope/*/bottom"); none checks every shape and draws nothing. Its rule and the list are in FaceLight and FaceLightTest.
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-}" in -h|--help) sed -n '2,4s/^# //p' "$0"; exit 0 ;; esac
[ -n "${1:-}" ] && export VR_FACES="$1"
log=$(mktemp); trap 'rm -f "$log"' EXIT
if tools/light.sh ./gradlew --offline fastTest --rerun --tests '*FaceLightTest' > "$log" 2>&1; then
    echo "no side is dark or the wrong way round"
else
    grep -h -o 'AssertionFailedError: [^"]*' build/test-results/fastTest/TEST-*FaceLightTest.xml 2>/dev/null | head -1 | grep . || tail -30 "$log"
    exit 1
fi
[ -z "${1:-}" ] || ls build/face-light/*.png

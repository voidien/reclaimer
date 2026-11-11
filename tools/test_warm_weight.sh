#!/usr/bin/env bash
# Tests which lock tools/gametest-warm.sh takes: the light one when nothing needs a compile, the heavy one otherwise. It runs a
# copy of the script in a made-up checkout, so no server, no Gradle and neither real lock is touched.
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
export VR_LIGHT_LOCK=$tmp/light.lock
# tools/verify.sh may itself run under tools/heavy.sh: the script under test must not see that.
unset VR_HEAVY_HELD VR_WARM_LOCK
mkdir -p "$tmp/tools" "$tmp/build" "$tmp/src/main/java" "$tmp/src/main/resources" "$tmp/src/test/java"
cp tools/gametest-warm.sh "$tmp/tools/"
# A stand-in for tools/heavy.sh: it notes that the heavy lock was asked for and runs the command as the real one does.
cat > "$tmp/tools/heavy.sh" <<'H'
#!/usr/bin/env bash
echo heavy >> "$(dirname "$0")/../asked"
VR_HEAVY_HELD=1 exec "$@"
H
chmod +x "$tmp/tools/heavy.sh"
warm=$tmp/tools/gametest-warm.sh
at=$tmp/build/gametest-warm-main.stamp.at
echo 'class A {}' > "$tmp/src/main/java/A.java"
echo '{}' > "$tmp/src/main/resources/a.json"
echo 'class T {}' > "$tmp/src/test/java/T.java"
: > "$tmp/build.gradle"

check "no compile yet is heavy" heavy "$("$warm" weight)"
touch -d '+10 seconds' "$at"
check "nothing newer than the last compile is light" light "$("$warm" weight)"
check "the other suite has its own compile time" heavy "$("$warm" weight aero)"
touch -d '+20 seconds' "$tmp/src/test/java/T.java"
check "a unit test is not compiled for the server" light "$("$warm" weight)"
touch -d '+20 seconds' "$tmp/src/main/java/A.java"
check "a newer source is heavy" heavy "$("$warm" weight)"
touch -d '+30 seconds' "$at"
touch -d '+40 seconds' "$tmp/src/main/resources/a.json"
check "a newer resource is heavy" heavy "$("$warm" weight)"
touch -d '+50 seconds' "$at"
touch -d '+60 seconds' "$tmp/build.gradle"
check "a newer build file is heavy" heavy "$("$warm" weight)"

# A heavy run asks tools/heavy.sh for the lock; there is no server here, so the run then ends with status 1.
"$warm" run main x 2>/dev/null; check "a heavy run gets as far as looking for the server" 1 $?
check "a heavy run asked for the heavy lock" 1 "$(grep -c heavy "$tmp/asked" 2>/dev/null)"
VR_HEAVY_HELD=1 "$warm" run main x 2>/dev/null
check "under tools/heavy.sh it does not ask again" 1 "$(grep -c heavy "$tmp/asked" 2>/dev/null)"

# A light run takes the light lock and never the heavy one: it waits for a light job and not for tools/heavy.sh.
touch -d '+70 seconds' "$at"
: > "$tmp/asked"
( flock 9; sleep 1 ) 9>"$VR_LIGHT_LOCK" &
sleep 0.2
start=$(date +%s%N)
"$warm" run main x 2>/dev/null
waited=$(( ($(date +%s%N) - start) / 100000000 ))
wait
check "a light run waits for the light lock" yes "$([ "$waited" -ge 6 ] && echo yes || echo "no, ${waited} tenths")"
check "a light run never asks for the heavy lock" 0 "$(grep -c heavy "$tmp/asked")"
[ "$fails" -eq 0 ] && echo "all warm weight tests passed"
exit "$fails"

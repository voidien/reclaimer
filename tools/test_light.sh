#!/usr/bin/env bash
# Tests tools/light.sh: what it lets through, what it refuses, and that two light jobs take turns while a heavy lock is ignored.
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
export VR_LIGHT_LOCK=$tmp/light.lock
# A stand-in for the wrapper: it notes its arguments and how long it ran.
cat > "$tmp/gradlew" <<'G'
#!/usr/bin/env bash
echo "start $*" >> "$(dirname "$0")/calls"
sleep "${VR_TEST_SLEEP:-0}"
echo "end $*" >> "$(dirname "$0")/calls"
G
chmod +x "$tmp/gradlew"
light=$PWD/tools/light.sh

"$light" "$tmp/gradlew" compileJava -q; check "a compile runs" 0 $?
"$light" "$tmp/gradlew" compileTestJava fastTest -q; check "compile and fastTest run" 0 $?
"$light" "$tmp/gradlew" fastTest --tests '*WarmRunsTest' -q; check "a test filter is not a task" 0 $?
"$light" "$tmp/gradlew" build 2>/dev/null; check "a build is refused" 2 $?
"$light" "$tmp/gradlew" compileJava runGameTestServer 2>/dev/null; check "a GameTest run is refused beside a light task" 2 $?
"$light" "$tmp/gradlew" -q 2>/dev/null; check "no task is refused" 2 $?
"$light" "$tmp/gradlew" compileJava -PgametestWarm 2>/dev/null; check "a property is refused" 2 $?
"$light" tools/verify.sh 2>/dev/null; check "a script is refused" 2 $?
"$light" 2>/dev/null; check "no command is refused" 2 $?
check "a refused command never ran" 3 "$(grep -c '^start' "$tmp/calls")"

# Two light jobs take turns: the second starts after the first ends.
: > "$tmp/calls"
VR_TEST_SLEEP=1 "$light" "$tmp/gradlew" compileJava &
sleep 0.3
"$light" "$tmp/gradlew" fastTest 2>/dev/null
wait
check "two light jobs take turns" "start compileJava,end compileJava,start fastTest,end fastTest" "$(paste -sd, "$tmp/calls")"

# A held heavy lock does not hold a light job back.
heavy=$tmp/heavy.lock
( flock 9; sleep 2 ) 9>"$heavy" &
sleep 0.2
SECONDS=0
"$light" "$tmp/gradlew" compileJava
check "a light job runs beside a heavy one" 0 "$SECONDS"
wait
[ "$fails" -eq 0 ] && echo "all light.sh tests passed"
exit "$fails"

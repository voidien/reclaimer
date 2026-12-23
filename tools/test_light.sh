#!/usr/bin/env bash
# Tests tools/light.sh: what it lets through, what it refuses, that two light jobs take turns, and that a heavy lock is ignored but for one
# held in the same checkout.
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
export VR_LIGHT_LOCK=$tmp/light.lock
# Run inside a light-lane fault check, this test inherits VR_LIGHT_LANE=1: its own checks must see only what light.sh sets. Run by a
# verify, it inherits VR_HEAVY_HELD=1 and the machine's heavy lock is held in this checkout: it reads a heavy lock of its own.
unset VR_LIGHT_LANE VR_HEAVY_HELD
export VR_HEAVY_LOCK=$tmp/heavy.lock VR_LIGHT_POLL=0.2
mem() { echo "MemAvailable: $(($1 * 1048576)) kB" > "$tmp/meminfo.new"; mv "$tmp/meminfo.new" "$tmp/meminfo"; }
mem 16
export VR_HEAVY_MEMINFO=$tmp/meminfo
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
"$light" "$tmp/gradlew" fastTest -q --rerun --tests '*WarmRunsTest'; check "--rerun with fastTest alone runs" 0 $?
"$light" "$tmp/gradlew" compileJava fastTest --rerun 2>/dev/null; check "--rerun beside a compile is refused" 2 $?
check "a refused command never ran" 4 "$(grep -c '^start' "$tmp/calls")"

# Faults and tool tests (n1201c-heavy-light-lane), in a made-up checkout: a stand-in fault.py whose --lane says heavy for a main, aero,
# restart or datagen target and "bad" for a command line it cannot read, and stand-in tool tests; each notes how it was run.
work=$tmp/work
mkdir -p "$work/tools"
export CALLS=$work/calls
cat > "$work/tools/fault.py" <<'F'
#!/usr/bin/env python3
import os, sys
args = sys.argv[1:]
if args[:1] == ["--lane"]:
    if "bad" in args:
        sys.exit("fault.py: cannot read this")
    print("heavy" if any(a.split(" ")[0] in ("main", "aero", "restart", "datagen") for a in args) else "light")
    for a in args:
        if a.startswith("tool "):
            print(a)
    sys.exit(0)
with open(os.environ["CALLS"], "a") as f:
    f.write("fault light=%s %s\n" % (os.environ.get("VR_LIGHT_LANE", "-"), " ".join(args)))
F
for name in test_fault.py test_brand_new.py; do
    printf '#!/usr/bin/env python3\nimport os, sys\nopen(os.environ["CALLS"], "a").write("%s light=" + os.environ.get("VR_LIGHT_LANE", "-") + " " + " ".join(sys.argv[1:]) + "\\n")\n' "$name" > "$work/tools/$name"
done
printf '#!/bin/sh\necho "test_ship.sh light=${VR_LIGHT_LANE:--} $*" >> "$CALLS"\n' > "$work/tools/test_ship.sh"
chmod +x "$work/tools/"*
cd "$work"
: > "$CALLS"
"$light" tools/fault.py "unit *FooTest" A.java old new; check "a unit fault runs" 0 $?
"$light" python3 tools/fault.py --no-baseline "unit *A" A.java o n -- "tool python3 tools/test_fault.py" B.py o n; check "unit and listed tool faults run" 0 $?
"$light" tools/fault.py "unit *A" A.java o n -- "main aTest" B.java o n 2>/dev/null; check "a chain with a GameTest fault is refused" 2 $?
"$light" tools/fault.py "datagen" A.java o n 2>/dev/null; check "a datagen fault is refused" 2 $?
"$light" tools/fault.py "restart main aTest" A.java o n 2>/dev/null; check "a restart fault is refused" 2 $?
"$light" tools/fault.py "tool tools/verify.sh" A.java o n 2>/dev/null; check "a tool fault running a script off the list is refused" 2 $?
"$light" tools/fault.py "tool python3 tools/test_brand_new.py" A.java o n 2>/dev/null; check "a tool fault running an unlisted test is refused" 2 $?
"$light" tools/fault.py "unit *A" bad 2>/dev/null; check "a fault line fault.py cannot read is refused" 2 $?
"$light" python3 tools/test_fault.py; check "a listed Python tool test runs" 0 $?
"$light" tools/test_ship.sh -v; check "a listed shell tool test runs, with its arguments" 0 $?
said=$("$light" bash tools/test_fault.py 2>&1); check "a Python test under bash is refused" 2 $?
check "light.sh refused it, not bash" 1 "$(grep -c '^light.sh: only' <<< "$said")"
"$light" python3 tools/test_brand_new.py 2>/dev/null; check "an unlisted tool test is refused" 2 $?
"$light" python3 -c 'print(1)' 2>/dev/null; check "other Python is refused" 2 $?
"$light" python3 tools/progress_fold.py 2>/dev/null; check "a tool that is no test is refused" 2 $?
# A fault is run with VR_LIGHT_LANE=1; a tool test is not (fault.py would read it, and a test of fault.py must not see it).
check "what ran, and how" "fault light=1 unit *FooTest A.java old new,fault light=1 --no-baseline unit *A A.java o n -- tool python3 tools/test_fault.py B.py o n,test_fault.py light=- ,test_ship.sh light=- -v" "$(paste -sd, "$CALLS")"
cd - >/dev/null

# The real list (n1203u-idea-light-list): each name is a test that is there, the Mission Control tests are on it, and no name is twice.
listed=$(sed -n '/^LIGHT_TOOL_TESTS="/,/"$/p' "$light" | sed 's/^LIGHT_TOOL_TESTS="//; s/"$//')
missing=""
for name in $listed; do [ -f "tools/$name" ] || missing="$missing $name"; done
check "every test on the list is a file in tools/" "" "$missing"
check "no test is on the list twice" "" "$(tr ' ' '\n' <<< "$listed" | grep . | sort | uniq -d | paste -sd' ')"
for name in test_mission_collect.py test_mission_server.py test_mission_timeline.py test_mission_look.py test_mission_phone_width.py test_mission_sections.py test_mission_summaries.py test_ci_post.py; do
    check "$name is on the list" 1 "$(tr ' ' '\n' <<< "$listed" | grep -cx "$name")"
done

# Two light jobs take turns: the second starts after the first ends.
: > "$tmp/calls"
VR_TEST_SLEEP=1 "$light" "$tmp/gradlew" compileJava &
sleep 0.3
"$light" "$tmp/gradlew" fastTest 2>/dev/null
wait
check "two light jobs take turns" "start compileJava,end compileJava,start fastTest,end fastTest" "$(paste -sd, "$tmp/calls")"

# A heavy lock held in another folder does not hold a light job back (the holder is a flock, as tools/heavy.sh's is).
heavy=$VR_HEAVY_LOCK
( cd "$tmp" && exec flock "$heavy" sleep 2 ) &
sleep 0.3
SECONDS=0
"$light" "$tmp/gradlew" compileJava
check "a light job runs beside a heavy one in another checkout" 0 "$SECONDS"
wait

# One held in this checkout does (n1205f-idea-light-lane-same-checkout): the light job starts once it ends, and says why it waits.
: > "$tmp/calls"
( flock "$heavy" bash -c "sleep 1.5; echo heavy-end >> '$tmp/calls'" ) &
sleep 0.3
said=$("$light" "$tmp/gradlew" compileJava 2>&1 >/dev/null)
wait
check "a light job waits for a heavy one in its checkout" "heavy-end,start compileJava,end compileJava" "$(paste -sd, "$tmp/calls")"
check "it says why it waits" 1 "$(grep -c 'waiting for the heavy job in this checkout' <<< "$said")"

# A light job run from inside that heavy job (VR_HEAVY_HELD=1) does not wait on it.
( flock "$heavy" sleep 2 ) &
sleep 0.3
SECONDS=0
VR_HEAVY_HELD=1 "$light" "$tmp/gradlew" compileJava
check "a light job inside the heavy job runs at once" 0 "$SECONDS"
wait

# Little memory beside a heavy job in another checkout, in either slot: the light job waits until there is enough (light-memory-gate).
for slot in "$heavy" "$heavy.2"; do
    : > "$tmp/calls"
    mem 2
    ( cd "$tmp" && exec flock "$slot" sleep 2.5 ) &
    ( sleep 1.2; echo memory-back >> "$tmp/calls"; mem 16 ) &
    sleep 0.3
    said=$("$light" "$tmp/gradlew" compileJava 2>&1 >/dev/null)
    check "a light job waits for memory beside ${slot##*/}" "memory-back,start compileJava,end compileJava" "$(paste -sd, "$tmp/calls")"
    check "it says it waits for memory" 1 "$(grep -c 'waiting for memory: 2048 MB' <<< "$said")"
    wait
done
# With no heavy job it goes at once, however little there is.
mem 1
SECONDS=0
timeout 5 "$light" "$tmp/gradlew" compileJava 2>/dev/null
check "little memory and no heavy job: it runs at once" "0 yes" "$? $([ "$SECONDS" -lt 3 ] && echo yes)"
[ "$fails" -eq 0 ] && echo "all light.sh tests passed"
exit "$fails"

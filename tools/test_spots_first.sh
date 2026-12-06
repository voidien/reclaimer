#!/usr/bin/env bash
# Tests tools/spots-first.sh, and that tools/heavy.sh queues nothing when it fails: in a throwaway git repo, with a stand-in for the
# light run of GameTestSpotsTest (VR_SPOTS_CHECK). Starts no Gradle, game or client.
set -u
cd "$(dirname "$0")/.."
repo=$PWD
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
unset VR_HEAVY_SPOTS VR_HEAVY_HELD VR_SPOTS_BASE

w=$tmp/w
mkdir -p "$w/tools" "$w/src/test/java/com/voidreclaimer/gametest" "$w/src/main/java/com/voidreclaimer/gametest" "$w/build/test-results/fastTest"
cp tools/spots-first.sh tools/heavy.sh "$w/tools/"
touch "$w/src/test/java/com/voidreclaimer/gametest/GameTestSpotsTest.java"
echo "class A {}" > "$w/src/main/java/com/voidreclaimer/gametest/A.java"
echo build/ > "$w/.gitignore"
# A stand-in GameTest run: notes that it ran.
printf '#!/usr/bin/env bash\necho ran >> "%s/ran"\n' "$tmp" > "$w/tools/gametest.sh"
chmod +x "$w/tools/gametest.sh"
# The stand-in check notes each call; VR_TEST_RESULT says how it ends: pass, clash (writes a failure) or broken (writes nothing).
cat > "$tmp/check" <<'C'
#!/usr/bin/env bash
echo call >> "$(dirname "$0")/calls"
case "${VR_TEST_RESULT:-pass}" in
    pass) exit 0 ;;
    clash)
        printf '<testsuite>\n<failure message="x">two tests clash: ATests.one (1, 2, 3) radius 4 and BTests.two</failure>\n</testsuite>\n' \
            > build/test-results/fastTest/TEST-com.voidreclaimer.gametest.GameTestSpotsTest.xml
        exit 1 ;;
    *) exit 1 ;;
esac
C
chmod +x "$tmp/check"
export VR_SPOTS_CHECK=$tmp/check
cd "$w" || exit 1
git init -q -b main . && git add -A && git -c user.name=t -c user.email=t@t commit -qm base && git update-ref refs/remotes/origin/main HEAD

calls() { if [ -f "$tmp/calls" ]; then wc -l < "$tmp/calls" | tr -d ' '; else echo 0; fi; }
spots() { rm -f "$tmp/calls"; tools/spots-first.sh "$@" 2> "$tmp/err"; echo "$?/$(calls)"; }

check "a ship checks nothing" 0/0 "$(spots tools/ship.sh "subject" "title" body.md)"
check "a GameTest run with the tests as on main checks nothing" 0/0 "$(spots tools/gametest.sh main SomeFilter)"
echo "class B {}" > src/main/java/com/voidreclaimer/gametest/B.java
check "a new GameTest file is checked" 0/1 "$(spots tools/gametest.sh main SomeFilter)"
check "bash tools/gametest.sh aero is checked" 0/1 "$(spots bash tools/gametest.sh aero X)"
check "a restart run is checked" 0/1 "$(spots tools/gametest.sh restart main X)"
check "a warm run is checked" 0/1 "$(spots tools/gametest-warm.sh run main X)"
check "starting the warm server checks nothing" 0/0 "$(spots tools/gametest-warm.sh start)"
check "a GameTest fault is checked" 0/1 "$(spots python3 -I tools/fault.py --warm "main X" F a b)"
check "a unit fault checks nothing" 0/0 "$(spots python3 tools/fault.py "unit *XTest" F a b)"
check "a tool fault checks nothing" 0/0 "$(spots tools/fault.py "tool tools/test_x.sh" F a b)"
check "VR_HEAVY_SPOTS=0 checks nothing" 0/0 "$(VR_HEAVY_SPOTS=0 spots tools/gametest.sh main X)"
check "a job inside a heavy job checks nothing" 0/0 "$(VR_HEAVY_HELD=1 spots tools/gametest.sh main X)"

git add -A && git -c user.name=t -c user.email=t@t commit -qm b
check "a committed change on the branch is checked" 0/1 "$(spots tools/gametest.sh main X)"
echo "class B { int x; }" > src/main/java/com/voidreclaimer/gametest/B.java
git add -A && git -c user.name=t -c user.email=t@t commit -qm b2 && git update-ref refs/remotes/origin/main HEAD
check "once main has it, nothing to check" 0/0 "$(spots tools/gametest.sh main X)"
echo "class A { int y; }" > src/main/java/com/voidreclaimer/gametest/A.java
check "a changed tracked file is checked" 0/1 "$(spots tools/gametest.sh main X)"
echo "class C {}" > src/main/java/com/voidreclaimer/Other.java
git checkout -q -- src/main/java/com/voidreclaimer/gametest/A.java
check "a change outside the GameTest folder checks nothing" 0/0 "$(spots tools/gametest.sh main X)"
echo "class A { int y; }" > src/main/java/com/voidreclaimer/gametest/A.java

check "a clash stops the run" 1/1 "$(VR_TEST_RESULT=clash spots tools/gametest.sh main X)"
grep -q "ATests.one (1, 2, 3) radius 4" "$tmp/err"; check "the clash's message is shown" 0 $?
grep -q "VR_HEAVY_SPOTS=0" "$tmp/err"; check "how to run anyway is shown" 0 $?
check "a check that did not run stops the run" 1/1 "$(VR_TEST_RESULT=broken spots tools/gametest.sh main X)"
grep -q "did not run" "$tmp/err"; check "an old clash is not shown for a check that did not run" 0 $?
grep -q "ATests" "$tmp/err"; check "the old result is gone" 1 $?
mv src/test/java/com/voidreclaimer/gametest/GameTestSpotsTest.java "$tmp/"
check "a checkout without the test checks nothing" 0/0 "$(VR_TEST_RESULT=clash spots tools/gametest.sh main X)"
mv "$tmp/GameTestSpotsTest.java" src/test/java/com/voidreclaimer/gametest/

# Through tools/heavy.sh: a clash queues nothing and runs nothing; a pass runs the job.
export VR_HEAVY_LOCK=$tmp/heavy.lock VR_HEAVY_JOBLOG="" VR_HEAVY_DAEMON_LOGS=""
rm -f "$tmp/ran"
VR_TEST_RESULT=clash tools/heavy.sh tools/gametest.sh main X 2> /dev/null; check "heavy.sh fails on a clash" 1 $?
check "heavy.sh ran nothing on a clash" no "$([ -f "$tmp/ran" ] && echo yes || echo no)"
check "heavy.sh left no ticket on a clash" 0 "$(ls "$tmp/heavy.lock.queue" 2> /dev/null | wc -l | tr -d ' ')"
VR_TEST_RESULT=pass tools/heavy.sh tools/gametest.sh main X 2> /dev/null; check "heavy.sh runs the job once the spots pass" 0 $?
check "the job ran" yes "$([ -f "$tmp/ran" ] && echo yes || echo no)"

cd "$repo" || exit 1
[ "$fails" -eq 0 ] && echo "all passed" || { echo "$fails failed"; exit 1; }

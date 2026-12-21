#!/usr/bin/env bash
# Tests tools/gametest.sh against a stand-in for ./gradlew, in a made-up checkout: no server. That the run before's log is kept as .prev (older ones as .prev2 and .prev3, n1201g-gametest-prev-ring),
# that a scratch run (VR_GAMETEST_SCRATCH, tools/fault.py's runs) leaves .prev to the log from before the scratch runs
# (n1201d-gametest-log-prev), and that a filter term which picked nothing because it names a restart test says which and how to run it,
# in its suite, both on status 3 and when no test was left at all (n1201d-gametest-restart-filter).
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
has() { if grep -qF -- "$2" "$tmp/out"; then echo "ok: $1"; else echo "FAIL: $1 (no \"$2\" in the output:)"; cat "$tmp/out"; fails=$((fails + 1)); fi; }
hasnt() { if grep -qF -- "$2" "$tmp/out"; then echo "FAIL: $1 (\"$2\" in the output:)"; cat "$tmp/out"; fails=$((fails + 1)); else echo "ok: $1"; fi; }
mkdir -p "$tmp/tools" "$tmp/src/main/java/x" "$tmp/locks"
cp tools/gametest.sh tools/test-slots.sh "$tmp/tools/"
# The stand-in for Gradle: records its arguments and prints the file "canned", as the server's console would.
cat > "$tmp/gradlew" <<'G'
#!/usr/bin/env bash
root=$(dirname "$0")
echo "$*" > "$root/args"
# A test that looks at a run while its server is up has it last as many seconds as the file "hold" says.
[ ! -e "$root/hold" ] || sleep "$(cat "$root/hold")"
cat "$root/canned"
G
chmod +x "$tmp/gradlew" "$tmp/tools/"*.sh
# Two test classes, one of each suite, with restart pairs and a plain test; a third with ten pairs, more than the hint lists.
cat > "$tmp/src/main/java/x/PairGameTests.java" <<'J'
@GameTestHolder(VoidReclaimer.MOD_ID)
public final class PairGameTests {
    public static void aPlainTest(GameTestHelper helper) {}
    public static void aPairOneBeforeRestart(GameTestHelper helper) {}
    public static void aPairOneAfterRestart(GameTestHelper helper) {}
    public static void aPairTwoBeforeRestart(GameTestHelper helper) {}
    public static void aPairTwoAfterRestart(GameTestHelper helper) {}
}
J
cat > "$tmp/src/main/java/x/ShipPairGameTests.java" <<'J'
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
public final class ShipPairGameTests {
    public static void aShipPairBeforeRestart(GameTestHelper helper) {}
    public static void aShipPairAfterRestart(GameTestHelper helper) {}
}
J
{ echo "@GameTestHolder(VoidReclaimer.MOD_ID)"; echo "public final class BulkGameTests {"
  for i in 01 02 03 04 05 06 07 08 09 10; do
    echo "    public static void bulk${i}BeforeRestart(GameTestHelper helper) {}"; echo "    public static void bulk${i}AfterRestart(GameTestHelper helper) {}"
  done; echo "}"; } > "$tmp/src/main/java/x/BulkGameTests.java"
export VR_GAMETEST_SLOTS=1 VR_SLOT_LOCK_DIR=$tmp/locks
unset VR_WAIT_DIR VR_GAMETEST_SCRATCH VR_KEEP_WORLD VR_TICK_RATE VR_CHUNK_DELAY VR_CHUNK_SAVES VR_LANE VR_SHUFFLE VR_DEBUG_LOG
passed="[1] [Server thread/INFO] [minecraft/GameTestServer]: All 1 required tests passed :)"
run() { # canned-text [gametest.sh args...]   prints the status; the output is in $tmp/out
    printf '%s\n' "$1" > "$tmp/canned"; shift
    (cd "$tmp" && tools/gametest.sh "$@") > "$tmp/out" 2>&1
    echo $?
}
log=$tmp/build/gametest-main.log

# A run starts with none of the last one's saved data of ours: a drone index left there names drones that are gone (2026-12-21).
data=$tmp/run/world/data
leftover() { mkdir -p "$data"; touch "$data/void_reclaimer_drone_index.dat" "$data/void_reclaimer_ghosts.dat" "$data/random_sequences.dat"; }
leftover
VR_KEEP_WORLD=1 run "$passed" main > /dev/null
check "a kept world keeps our saved data" "random_sequences.dat void_reclaimer_drone_index.dat void_reclaimer_ghosts.dat" "$(ls "$data" | xargs)"
run "$passed" main > /dev/null
check "a run drops our saved data, and only ours" random_sequences.dat "$(ls "$data" | xargs)"
rm -rf "$tmp/run" "$tmp/build"

# The run before's log is kept as .prev; the first run has none to keep.
check "a green run" 0 "$(run "$passed BENCH one" main)"
check "the first run keeps no .prev" no "$([ -e "$log.prev" ] && echo yes || echo no)"
check "the next run" 0 "$(run "$passed two" main)"
check "the run before's log is .prev" yes "$(grep -q "BENCH one" "$log.prev" && echo yes || echo no)"
check "the log is the last run's" yes "$(grep -q "two" "$log" && ! grep -q "BENCH one" "$log" && echo yes || echo no)"
check "the aero suite keeps its own" no "$([ -e "$tmp/build/gametest-aero.log.prev" ] && echo yes || echo no)"

# A bench run, then a fault chain's scratch runs: .prev holds the bench's log through them all, and the next plain run keeps it there.
run "$passed BENCH numbers" main > /dev/null
VR_GAMETEST_SCRATCH=1 run "$passed baseline" main > /dev/null
check "a scratch run keeps the bench log as .prev" yes "$(grep -q "BENCH numbers" "$log.prev" && echo yes || echo no)"
VR_GAMETEST_SCRATCH=1 run "$passed fault" main > /dev/null
check "a second scratch run leaves .prev alone" yes "$(grep -q "BENCH numbers" "$log.prev" && echo yes || echo no)"
check "the scratch run's log is there to read" yes "$(grep -q "fault" "$log" && echo yes || echo no)"
run "$passed after" main > /dev/null
check "the plain run after them leaves .prev alone" yes "$(grep -q "BENCH numbers" "$log.prev" && echo yes || echo no)"
check "and leaves no scratch mark" no "$([ -e "$log.scratch" ] && echo yes || echo no)"
run "$passed later" main > /dev/null
check "the one after that keeps its log as .prev" yes "$(grep -q "after" "$log.prev" && echo yes || echo no)"
# The ring (n1201g-gametest-prev-ring): the older logs move down to .prev2 and .prev3, and the oldest falls off.
check "the bench log moved down to .prev2" yes "$(grep -q "BENCH numbers" "$log.prev2" && echo yes || echo no)"
run "$passed ring1" main > /dev/null
check "and on to .prev3" yes "$(grep -q "BENCH numbers" "$log.prev3" && echo yes || echo no)"
check "with the next two above it" yes "$(grep -q "later" "$log.prev" && grep -q "after" "$log.prev2" && echo yes || echo no)"
run "$passed ring2" main > /dev/null
check "then it falls off the ring" no "$(grep -qs "BENCH numbers" "$log" "$log.prev" "$log.prev2" "$log.prev3" && echo yes || echo no)"
check "and no fourth copy is kept" no "$([ -e "$log.prev4" ] && echo yes || echo no)"

# A term naming a restart pair picked nothing (status 3): the pair is named, with the line that runs it, and the term that is only
# misspelled names none.
nomatch() { echo "[2] [Server thread/ERROR] [void_reclaimer/]: VR_FILTER_NO_MATCH $1: the filter term matches no test of this suite (another suite's, or misspelled)"; }
check "a pair's term fails the run" 3 "$(run "$passed
$(nomatch aPairOne)
$(nomatch aMisspelt)" main "aPlainTest,aPairOne,aMisspelt")"
has "the term is named as unmatched" "the filter term(s) aMisspelt aPairOne: matched no test of the main suite"
has "the pair is named with its command" "  tools/restart-test.sh main aPairOne"
has "the hint names the term" "the term aPairOne names restart test(s)"
hasnt "a half of another pair is not named" "aPairTwo"
hasnt "a misspelt term names no restart test" "the term aMisspelt"
hasnt "a half's suffix is not part of the name" "aPairOneBeforeRestart"
check "the filter reached Gradle" yes "$(grep -q -- "-PgametestFilter=aPlainTest,aPairOne,aMisspelt" "$tmp/args" && echo yes || echo no)"

# The other suite's pair is named with its own suite; a class name names each of its pairs, and case does not matter.
run "$passed
$(nomatch ashippair)" main "aPlainTest,ashippair" > /dev/null
has "another suite's pair runs in its suite" "  tools/restart-test.sh aero aShipPair"
run "$passed
$(nomatch PairGameTests)" main "PairGameTests" > /dev/null
has "a class names its first pair" "  tools/restart-test.sh main aPairOne"
has "and its second" "  tools/restart-test.sh main aPairTwo"

# A term naming more than eight pairs lists the first eight, then how many more there are.
run "$passed
$(nomatch BulkGameTests)" main "aPlainTest,BulkGameTests" > /dev/null
check "a broad term lists eight pairs" 8 "$(grep -c '^  tools/restart-test.sh ' "$tmp/out")"
has "the eighth is listed" "  tools/restart-test.sh main bulk08"
hasnt "the ninth is not" "bulk09"
has "the rest are counted" "  and 2 more (grep -rn"

# Every term picked nothing, so the server had no test: the run is red, and the restart pairs are still named.
check "a run left with no test" 1 "$(run "[1] [main/ERROR] [minecraft/]: java.lang.IllegalArgumentException: No test functions were given!" main "aPairTwo")"
has "names the pair when no test was left" "  tools/restart-test.sh main aPairTwo"

# A green run says nothing of restart tests.
check "a green filtered run" 0 "$(run "$passed" main "aPlainTest")"
hasnt "a green run names no restart test" "restart-test.sh"

# While a run waits for a GameTest slot, or for its checkout's suite lock, it leaves a file in $VR_WAIT_DIR, and takes it away once it
# holds both, or when it is stopped while it waits: tools/ship.sh leaves those seconds out of verify's limit (n1203s-i-ship-verify-timeout).
mkdir -p "$tmp/waits"
printf '%s\n' "$passed" > "$tmp/canned"
waits() { find "$tmp/waits" -type f | wc -l; }
echo 3 > "$tmp/hold"
for held in "$tmp/locks/void-reclaimer-gametest-1.lock" "$tmp/build/gametest-main.lock"; do
    flock "$held" sleep 2 &
    holder=$!
    sleep 0.5
    (cd "$tmp" && VR_WAIT_DIR=$tmp/waits exec tools/gametest.sh main) > "$tmp/out" 2>&1 &
    runner=$!
    sleep 1
    check "a run waiting for ${held##*/} leaves a file" 1 "$(waits)"
    sleep 2
    check "and takes it away once it holds the lock, while its server runs" 0 "$(waits)"
    wait "$runner"
    check "a run that waited for ${held##*/} still runs" 0 $?
    wait "$holder"
done
rm "$tmp/hold"
flock "$tmp/locks/void-reclaimer-gametest-1.lock" sleep 2.5 &
holder=$!
sleep 0.5
(cd "$tmp" && VR_WAIT_DIR=$tmp/waits exec tools/gametest.sh main) > "$tmp/out" 2>&1 &
runner=$!
sleep 1
kill "$runner"
wait "$runner" 2>/dev/null
check "a run stopped while it waits takes its file away" 0 "$(waits)"
wait "$holder"

if [ "$fails" -gt 0 ]; then echo "$fails check(s) failed"; exit 1; fi
echo "all gametest.sh checks passed"

#!/usr/bin/env bash
# Runs a GameTest suite, prints its summary and failures, and kills the server JVM, which usually hangs after the
# tests and would keep the world's session.lock for the next run.
#
#   tools/gametest.sh                      the main suite (runGameTestServer)
#   tools/gametest.sh aero                 the Aeronautics suite (runGameTestAeronautics)
#   tools/gametest.sh aero theHoldsStop    only tests whose class or name contains the term (comma-separated terms); a term that
#                                          picks no test of the suite fails the run (status 3), even while another term runs tests
#   tools/gametest.sh main "" 600          third argument: how wide to print failure lines (default 300)
#   tools/gametest.sh --tick-rate 20 main  held at that many ticks a second, not flat out: a test's timeout is in ticks, so this
#                                          changes how much real time each tick gives chunks, saves and physics threads. The main
#                                          suite takes about 4 minutes at 20. VR_TICK_RATE=20 does the same, and reaches
#                                          tools/restart-test.sh.
#   tools/gametest.sh --chunk-delay 20 main  a chunk's main-thread tasks wait for every 20th tick and a ship's plot chunks don't tick for
#                                          their first 20, so a test that needs a chunk within so many ticks fails every time, and not
#                                          one run in fifty. VR_CHUNK_DELAY=20 does the same,
#                                          and reaches tools/restart-test.sh.
#   tools/gametest.sh --entity-delay 150 main  a world chunk's block entities don't tick for their first 150 ticks, as a forced chunk's
#                                          whose entities still load on the IO worker (a busy runner): a test that needs a block entity
#                                          to tick in a chunk it did not wait for (TestAreas.whenBlocksTick) fails. VR_ENTITY_DELAY=150 too.
#   tools/gametest.sh --chunk-saves main   real chunk saves and a real stop, as CI runs both suites (-PgametestChunkSaves), with this
#                                          script's cleanup of what a run leaves behind: a bare ./gradlew run with saves keeps the last
#                                          run's dropped items in the world. VR_CHUNK_SAVES=1 does the same. The options can be given
#                                          in any order. The run starts on a fresh world and removes its own (VR_KEEP_WORLD=1 keeps it).
#   tools/gametest.sh --lane 1/2 main      only the first of two shares of the suite (-PgametestLane=1/2): a batch whole, the default
#                                          batch cut by class, the same cut every run. Run the shares in as many checkouts, each with its
#                                          own world, as the machine has test slots (tools/test-slots.sh). VR_LANE=1/2 does the same.
#   tools/gametest.sh --shuffle 7 main     the batches in the order seed 7 gives (-PgametestShuffle=7), not vanilla's fixed one, to find a
#                                          test that leaves something behind for a later batch: run by hand, never a branch's own
#                                          check. "--shuffle new" picks a seed. The seed is printed with the result: the same seed
#                                          gives the same order again while the set of batches is the same. VR_SHUFFLE=7 does the same.
#
# The server also ends itself, after a thread dump (a VR_WATCHDOG line, status 124), 300 s past this script's own bound: a wrapper that
# is stopped or killed leaves no JVM running outside the lock (-PgametestMaxSeconds, GameTestWatchdog).
# Exit status is 0 when every test passed, 3 when a filter term picked no test (each restart test such a term names is listed, with the
# tools/restart-test.sh line that runs it). The full log is kept in build/gametest-<suite>.log, and the run before's in
# build/gametest-<suite>.log.prev, the one before that in .prev2 and the one before that in .prev3, so a bench run's numbers outlive a
# restart test's two halves or a verify after it (n1201g-gametest-prev-ring). A run with VR_GAMETEST_SCRATCH=1 (every tools/fault.py
# run) still writes build/gametest-<suite>.log, but is not kept by the run after it: that run replaces its log and leaves .prev, .prev2
# and .prev3 as they were, so they keep the logs from before a whole fault chain (n1201d-gametest-log-prev).
set -u
cd "$(dirname "$0")/.."
rate=${VR_TICK_RATE:-}
delay=${VR_CHUNK_DELAY:-}
edelay=${VR_ENTITY_DELAY:-}
saves=${VR_CHUNK_SAVES:-}
lane=${VR_LANE:-}
shuffle=${VR_SHUFFLE:-}
while :; do
  case "${1:-}" in
    --tick-rate) rate=${2:?a tick rate, in ticks a second}; shift 2 ;;
    --chunk-delay) delay=${2:?a chunk delay, in ticks}; shift 2 ;;
    --entity-delay) edelay=${2:?an entity delay, in ticks}; shift 2 ;;
    --chunk-saves) saves=1; shift ;;
    --lane) lane=${2:?a lane, N/M}; shift 2 ;;
    --shuffle) shuffle=${2:?a seed, a whole number, or new}; shift 2 ;;
    *) break ;;
  esac
done
suite=${1:-main}
filter=${2:-}
width=${3:-300}
case "$suite" in
  main) task=runGameTestServer; run=gameTestServer; dir=run ;;
  aero) task=runGameTestAeronautics; run=gameTestAeronautics; dir=run-aero ;;
  *) echo "unknown suite $suite (main or aero)" >&2; exit 2 ;;
esac
log=build/gametest-$suite.log
mkdir -p build

# One server per world, and no more servers across every checkout than this machine runs at once (tools/test-slots.sh). Waits its
# turn. Gradle gets these locks closed below: a daemon it starts would hold them for hours. VR_SLOT_LOCK_DIR puts the slot locks in
# another folder than /tmp, for tools/test_gametest.sh, whose stand-in runs must not take a real run's slot.
# While it waits for either lock it leaves a file in $VR_WAIT_DIR, when that is set: tools/ship.sh sets it, and leaves those seconds
# out of the limit it gives tools/verify.sh, which counts only verify's own run (n1203s-i-ship-verify-timeout).
waiting() { [ -z "${VR_WAIT_DIR:-}" ] || : 2>/dev/null > "$VR_WAIT_DIR/gametest-$suite-$$" || true; }
waited() { [ -z "${VR_WAIT_DIR:-}" ] || rm -f "$VR_WAIT_DIR/gametest-$suite-$$"; }
trap waited EXIT
exec 8>"build/gametest-$suite.lock"
flock -n 8 || { waiting; flock 8; }
slots=$(tools/test-slots.sh)
slot() {
  while :; do
    for n in $(seq 1 "$slots"); do
      exec 9>"${VR_SLOT_LOCK_DIR:-/tmp}/void-reclaimer-gametest-$n.lock"
      if flock -n 9; then return; fi
    done
    waiting
    sleep 1
  done
}
slot
waited

# The JVM and nothing else: a pattern like `grep gameTest` also matches the shell running this script.
# Only this checkout's and this suite's: another worktree or the other suite may be running at the same time.
killjvm() { ps -eo pid,args | awk -v root="$PWD/build/moddev/$run" '$2 ~ /\/bin\/java$/ && index($0, root) {print $1}' | xargs -r kill; }

# The restart tests a filter term names, as "suite name" lines, the name without BeforeRestart or AfterRestart: the term in the test's class
# or method name, as GameTestFilter.matches reads it (case aside). The suite is the class's: AeronauticsGameTests.NAMESPACE is aero's.
restart_pairs() { # term
  local files
  files=$(grep -rlE --include='*.java' "(Before|After)Restart\(" src/main/java 2>/dev/null)
  [ -n "$files" ] || return 0
  tr '\n' '\0' <<< "$files" | xargs -0 awk -v term="$(tr '[:upper:]' '[:lower:]' <<< "$1")" '
    FNR == 1 { suite = "main"; cls = FILENAME; sub(/.*\//, "", cls); sub(/\.java$/, "", cls) }
    /@GameTestHolder\(AeronauticsGameTests\.NAMESPACE\)/ { suite = "aero" }
    match($0, /void [A-Za-z0-9_]+(Before|After)Restart\(/) {
      method = substr($0, RSTART + 5, RLENGTH - 6); name = method; sub(/(Before|After)Restart$/, "", name)
      if (index(tolower(cls), term) || index(tolower(method), term)) print suite " " name
    }' | sort -u
}

killjvm
# A run with real chunk saves starts on a fresh world, as every CI run does, and leaves none (below): the blocks it saved would sit in
# the next run's test spots, and a test that sets a chest over its old one finds the old stones in it (two drone tests, 2026-11-24).
# VR_KEEP_WORLD=1 keeps the world, to look at what the run left.
if [ -n "$saves" ] && [ -z "${VR_KEEP_WORLD:-}" ]; then rm -rf "$dir/world"; fi
# What a failed run left behind would decide this one: a wreck on a test's spot refuses a block, and a shell left on a test's way stops
# another in mid-air. Entities, forced chunks and each level's saved data attachments go; blocks stay, so a test still clears its own. The
# attachments hold railgun shots in flight, which reach the disk the moment they leave: one a run ended before it landed came down on the
# next long run's test spot when the world's clock reached it, a second crate where a test expected one. A fresh world, as CI has, holds
# none. Ships go too: Sable keeps them beside the chunks (sublevels/, with what it and we note about them in each level's data), and a
# test that fails never reaches the line that removes its ship. aShipFarOutStillStopsAtAWall once stopped 3.5 blocks short of its wall,
# three runs in a row, until the world was deleted; a left ship is the likely cause, though one failed run did not bring it back.
# Our own saved data goes as one, void_reclaimer_*.dat: the drone index kept the rows of the last run's drones, whose entities were gone,
# and a Station Core counted them as its own, so the second run of the suite in a checkout failed (2026-12-21).
# A restart test's second half keeps it all.
if [ -z "${VR_KEEP_WORLD:-}" ] && [ -d "$dir/world" ]; then
  find "$dir/world" -type d -name entities -prune -exec rm -rf {} +
  find "$dir/world" -type f -name chunks.dat -delete
  find "$dir/world" -type f -name neoforge_data_attachments.dat -delete
  find "$dir/world" -type d -name sublevels -prune -exec rm -rf {} +
  find "$dir/world" -type f \( -name 'sable_sub_level_*.dat' -o -name 'void_reclaimer_*.dat' -o -name aeronautics_unloaded_balloons.dat \) -delete
fi
# The mod's config too: a toml written under an older default keeps the old number for ever (massKilograms stayed 1000 after the default
# became 10), and a test that failed between setting a value and putting it back left it for the next run. CI's checkout has no config,
# so every value there is the default: the same here. A restart test's second half keeps what its first half set.
[ -n "${VR_KEEP_WORLD:-}" ] || rm -f "$dir/config/void_reclaimer-common.toml"
# The run before's log stays as .prev, the older ones moving down to .prev2 and .prev3 (a bench's numbers were lost to a fault run in the
# same ticket once), unless that run was a scratch one (VR_GAMETEST_SCRATCH, tools/fault.py's runs): then the ring still holds the logs
# from before the scratch runs began.
if [ -s "$log" ] && [ ! -e "$log.scratch" ]; then
  [ -e "$log.prev2" ] && mv -f "$log.prev2" "$log.prev3"
  [ -e "$log.prev" ] && mv -f "$log.prev" "$log.prev2"
  mv -f "$log" "$log.prev"
fi
rm -f "$log.scratch"
[ -n "${VR_GAMETEST_SCRATCH:-}" ] && : > "$log.scratch"
: > "$log"
args=()
[ -n "$filter" ] && args+=(-PgametestFilter="$filter")
[ -n "$rate" ] && args+=(-PgametestTickRate="$rate")
[ -n "$delay" ] && args+=(-PgametestChunkDelay="$delay")
[ -n "$edelay" ] && args+=(-PgametestEntityDelay="$edelay")
[ -n "$saves" ] && args+=(-PgametestChunkSaves)
[ -n "$lane" ] && args+=(-PgametestLane="$lane")
# The console shows INFO and up since 2026-12-01; VR_DEBUG_LOG=1 brings the DEBUG lines back into this run's log (build.gradle, -PdebugLog).
[ -n "${VR_DEBUG_LOG:-}" ] && args+=(-PdebugLog)
if [ -n "$shuffle" ]; then
  [ "$shuffle" = new ] && shuffle=$(( (RANDOM << 15) | RANDOM ))
  case "$shuffle" in ''|*[!0-9-]*) echo "--shuffle wants a whole number or new, not $shuffle" >&2; exit 2 ;; esac
  args+=(-PgametestShuffle="$shuffle")
fi
# Thirty minutes is far past a run at full speed: fifteen was, until the main suite's 1,875 tests took 16 minutes on the T14 under a ship's
# verify (2026-11-29) and a healthy server was killed two tests from its summary. A held run is as long as its ticks: give it three hours.
polls=900
[ -n "$rate" ] && polls=5400
# The server ends itself five minutes after that, with a thread dump, even when this script is gone by then (GameTestWatchdog).
args+=(-PgametestMaxSeconds=$((polls * 2 + 300)))
./gradlew "$task" "${args[@]}" > "$log" 2>&1 8>&- 9>&- &
gradle=$!
for _ in $(seq 1 "$polls"); do
  grep -aq "required tests\|BUILD FAILED\|error:" "$log" && break
  # A server that dies while mods load says none of those, and Gradle calls it a success.
  if ! kill -0 $gradle 2>/dev/null; then
    echo "the server ended with no test summary:"
    grep -a "Exception message\|Caused by 0" "$log" | head -3 | cut -c1-"$width"
    break
  fi
  sleep 2
done
sleep 2
grep -aE "required tests|failed at|error:|What went wrong" "$log" | grep -v "DEBUG\|WARN" | cut -c1-"$width" | head -12
[ -n "$shuffle" ] && echo "shuffled batch order, seed $shuffle (run it again: tools/gametest.sh --shuffle $shuffle $suite${filter:+ $filter})"
# A server that ran past its limit ended itself (GameTestWatchdog) and says so; its thread dump follows in the log.
grep -a "VR_WATCHDOG" "$log" | head -1 | cut -c1-"$width"
# The slowest tests: a batch lasts as long as its slowest test.
grep -a "VR_TEST_TIME" "$log" | sed 's/.*VR_TEST_TIME //' | sort -rn | head -5
# What a batch left behind, one kind a line: players still online and the test that joined each (LeftPlayers; one left in deep space
# despawns a later test's monster), and chunks held by a ticket that never runs out, ships still loaded and panes on a lit portal list
# (LeftBehind; each slows or disturbs every later batch), and ships seen listed while marked removed at a tick's start (what an autosave
# then would meet; ShipSaveGuard takes them off before a save), and test vessels Sable unloaded and keeps (one loads again in a later batch).
for kind in "PLAYERS:players left online" "CHUNKS:chunks left held" "SHIPS:ships left loaded" "PORTAL_PANES:portal panes left listed" \
    "MARKED_SHIPS:ships listed while marked removed" "SAVED_VESSELS:test vessels left unloaded and kept" \
    "AT_GATE:ships left at the gate on Earth, taken away"; do
  tag="VR_LEFT_${kind%%:*} after batch"
  left=$(grep -ac "$tag" "$log" || true)
  if [ "${left:-0}" -gt 0 ]; then
    echo "${kind#*:} after $left batch(es) (VR_LEFT_${kind%%:*} in $log), the first:"
    grep -a "$tag" "$log" | sed "s/.*VR_LEFT_${kind%%:*} //" | head -3 | cut -c1-"$width"
  fi
done
# CI has no killer: the server must exit by itself after the summary (GameTestStopMixin bounds the stop loop). Give it
# 60 s (a clean shutdown takes about 33 s, so 40 s warned falsely) and say so when it does not, so a shutdown hang
# is seen here and not first on CI.
for _ in $(seq 1 30); do kill -0 $gradle 2>/dev/null || break; sleep 2; done
if kill -0 $gradle 2>/dev/null; then echo "WARNING: the server did not exit within 60 s of the summary (killed); CI would hang"; fi
killjvm
wait $gradle 2>/dev/null
grep -aq "required tests passed" "$log"
status=$?
# A filter term that picks no test of this suite (another suite's, or misspelled) ran nothing, and said nothing while another term ran
# its tests: the run fails (GameTestFilterCheckMixin, n1130l-filter-term-matches-nothing).
unpicked=$(grep -a "VR_FILTER_NO_MATCH" "$log" | sed 's/.*VR_FILTER_NO_MATCH //; s/: the filter term.*//' | sort -u | tr '\n' ' ')
if [ -n "$unpicked" ]; then
  echo "the filter term(s) ${unpicked% }: matched no test of the $suite suite (another suite's, or misspelled)"
  status=3
fi
# A restart test's halves register only when a term is a half's whole name (GameTestFilter.registers), so a term naming the pair, or its
# class, picks nothing here: say which restart tests it names and how to run them (n1201d-gametest-restart-filter). A filter whose every
# term picked nothing leaves the server no test at all ("No test functions were given!"), so then every term is looked at.
terms=$unpicked
if [ -n "$filter" ] && grep -aqE "No test (functions|batches) were given" "$log"; then terms=$(tr ',' ' ' <<< "$filter"); fi
for term in $terms; do
  pairs=$(restart_pairs "$term")
  [ -n "$pairs" ] || continue
  echo "the term $term names restart test(s), which a plain run leaves out: each runs as a pair of servers with tools/restart-test.sh"
  head -8 <<< "$pairs" | while read -r pair_suite pair; do echo "  tools/restart-test.sh $pair_suite $pair"; done
  more=$(( $(grep -c . <<< "$pairs") - 8 ))
  [ "$more" -gt 0 ] && echo "  and $more more (grep -rn \"Restart(GameTestHelper\" src/main/java)"
done
if [ -n "$saves" ] && [ -z "${VR_KEEP_WORLD:-}" ]; then rm -rf "$dir/world"; fi
exit $status

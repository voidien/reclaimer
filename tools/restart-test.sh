#!/usr/bin/env bash
# Runs a GameTest that has to span a server restart: <name>BeforeRestart in one server, <name>AfterRestart in the next, on the
# same world. The first test either ends normally, so the server stops and saves, or calls RestartTests.crash(), which ends the
# JVM on the spot with nothing saved. These tests are never part of a normal run (GameTestFilter).
#
#   tools/restart-test.sh main aCrashKeepsOnlyWhatWasSaved
#   tools/restart-test.sh aero aHeldShipLoadsItself
#
# The ones whose first half ends normally also run together, as one pair of servers (tools/restart-batch.sh). VR_GAMETEST names the
# script it calls instead of tools/gametest.sh, for tools/test_restart_batch.sh.
set -u
cd "$(dirname "$0")/.."
suite=${1:?main or aero}
name=${2:?the test name, without BeforeRestart}
log=build/gametest-$suite.log
gametest=${VR_GAMETEST:-tools/gametest.sh}

# Each run starts from a fresh world: what a failed run leaves behind, such as forced chunks and entities, would decide the next
# one. Takes the world's lock first, so a run in progress keeps its world.
case "$suite" in
  main) dir=run ;;
  aero) dir=run-aero ;;
  *) echo "unknown suite $suite (main or aero)" >&2; exit 2 ;;
esac
mkdir -p build
(flock 9; rm -rf "$dir/world") 9>"build/gametest-$suite.lock"

# Prints why a half failed: Gradle's reason and the first exception or failed test, from that half's log.
why() {
    grep -a -A3 "What went wrong" "$1" | grep -av "^\* Try\|^--$" | head -6 | cut -c1-300 >&2
    grep -aE "failed at|Exception:|Caused by" "$1" | grep -av "DEBUG\|WARN" | head -4 | cut -c1-300 >&2
}

echo "== ${name}BeforeRestart"
"$gametest" "$suite" "${name}BeforeRestart"
first=$?
if grep -aq "VR_RESTART_CRASHED" "$log"; then
    echo "the server crashed on purpose"
elif [ "$first" -ne 0 ]; then
    echo "${name}BeforeRestart failed, so there is nothing to check after a restart" >&2
    # Gradle's reason is on the lines after "What went wrong", which tools/gametest.sh's summary leaves out; on a CI runner
    # this log is all there is to read (GitHub run 48245145247 showed only the header).
    why "$log"
    exit 1
fi
echo "== ${name}AfterRestart"
VR_KEEP_WORLD=1 "$gametest" "$suite" "${name}AfterRestart"
second=$?
# The world goes afterwards too, so the next plain run starts fresh: a restart test saves its chunks for real, and one whose second
# half failed before its cleanup left a pulsing Spire on disk that held its sector against a whole verify run (2026-11-11).
# VR_KEEP_RESTART_WORLD=1 keeps it, to look at what a failed run left.
if [ -z "${VR_KEEP_RESTART_WORLD:-}" ]; then
    (flock 9; rm -rf "$dir/world") 9>"build/gametest-$suite.lock"
fi
[ "$second" -ne 0 ] && why "$log"
exit "$second"

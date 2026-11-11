#!/usr/bin/env bash
# A GameTest server that stays up between runs, for iterating on a test or the code under it: a second run costs no server
# start, and a changed method body is swapped into the running server. Never a merge gate: tools/verify.sh, tools/ship.sh and
# CI start a fresh server every time (tools/gametest.sh).
#
#   tools/gametest-warm.sh start [main|aero]          start the server and return when it waits for requests
#   tools/gametest-warm.sh run [main|aero] [FILTER]   compile, swap the changed classes in, run the tests whose class or name
#                                                     contains a term (comma-separated; none means all), print the summary
#   tools/gametest-warm.sh swap [main|aero]           compile and swap the changed classes in, and run nothing (tools/fault.py --warm
#                                                     puts the good code back with it)
#   tools/gametest-warm.sh status [main|aero]         whether it is up
#   tools/gametest-warm.sh stop [main|aero]           end it
#
# `run` swaps in what a method does. A new, removed or renamed method or field (a new test too), or a changed mixin, needs
# `stop` and `start`: it says so. So does a changed data file or config default. Between runs the server removes the last run's
# players, loaded entities, forced chunks and ships; saved level data and the mod's static state stay until a restart, so a
# result that surprises is checked on a fresh server (tools/gametest.sh) before it is believed. Restart tests and benchmarks
# do not run here. A cold run of the same suite in this checkout (tools/gametest.sh, tools/verify.sh) ends the warm server:
# they share the world.
#
# Exit status is 0 when every test passed. The server's log is build/gametest-warm-<suite>.log.
set -u
cd "$(dirname "$0")/.."
ROOT=$PWD
cmd=${1:-}
suite=${2:-main}
filter=${3:-}
width=${4:-300}
case "$suite" in
  main) task=runGameTestServer; run=gameTestServer; dir=run; port=5006 ;;
  aero) task=runGameTestAeronautics; run=gameTestAeronautics; dir=run-aero; port=5007 ;;
  *) echo "unknown suite $suite (main or aero)" >&2; exit 2 ;;
esac
log=build/gametest-warm-$suite.log
stamp=build/gametest-warm-$suite.stamp

# This checkout's and this suite's server JVM, as tools/gametest.sh finds it.
pid() { ps -eo pid,args | awk -v root="$PWD/build/moddev/$run" '$2 ~ /\/bin\/java$/ && index($0, root) {print $1}'; }
# The JVM's properties are in an argument file the run task writes; a cold run rewrites it, and ends the warm server first.
warm() { [ -n "$(pid)" ] && grep -q "gametestWarm=true" "build/moddev/${run}RunVmArgs.txt" 2>/dev/null; }
# Hashes of the compiled classes: a recompile that changes nothing must not count as a change.
hashes() { find build/classes/java/main -name '*.class' -exec md5sum {} + | LC_ALL=C sort; }

case "$cmd" in
start)
    if warm; then echo "already running: $(pid)"; exit 0; fi
    [ -z "$(pid)" ] || { echo "a cold $suite run is going in this checkout: wait for it" >&2; exit 1; }
    mkdir -p build "$dir/warm"
    rm -f "$dir/warm/request"
    # A fresh start is as clean as a cold run's (tools/gametest.sh says why each of these goes).
    if [ -d "$dir/world" ]; then
        find "$dir/world" -type d -name entities -prune -exec rm -rf {} +
        find "$dir/world" -type f -name chunks.dat -delete
        find "$dir/world" -type f -name neoforge_data_attachments.dat -delete
        find "$dir/world" -type d -name sublevels -prune -exec rm -rf {} +
        find "$dir/world" -type f \( -name 'sable_sub_level_*.dat' -o -name void_reclaimer_ship_speeds.dat -o -name aeronautics_unloaded_balloons.dat \) -delete
    fi
    rm -f "$dir/config/void_reclaimer-common.toml"
    : > "$log"
    SECONDS=0
    ./gradlew classes -q || exit 1
    hashes > "$stamp"
    nohup ./gradlew "$task" -PgametestWarm >> "$log" 2>&1 &
    gradle=$!
    until grep -aq "VR_WARM ready" "$log"; do
        if grep -aq "BUILD FAILED\|error:" "$log" || ! kill -0 $gradle 2>/dev/null; then
            echo "the server did not start, see $log:" >&2
            grep -a "Exception message\|Caused by 0\|What went wrong\|error:" "$log" | head -5 | cut -c1-"$width" >&2
            exit 1
        fi
        [ $SECONDS -lt 300 ] || { echo "no 'VR_WARM ready' after 300 s, see $log" >&2; exit 1; }
        sleep 0.5
    done
    echo "warm $suite server ready after ${SECONDS}s"
    ;;
run|swap)
    warm || { echo "no warm $suite server: tools/gametest-warm.sh start $suite" >&2; exit 1; }
    SECONDS=0
    ./gradlew classes -q || exit 1
    if [ -n "$(find src/main/resources src/generated/resources -newer "$stamp" -type f 2>/dev/null | head -1)" ]; then
        echo "note: resource files changed since the server started; data and mixin config need stop and start to apply"
    fi
    hashes > "$stamp.new"
    changed=$(LC_ALL=C comm -13 "$stamp" "$stamp.new" | awk '{print $2}')
    if [ -n "$changed" ]; then
        if grep -q '/mixin/' <<< "$changed"; then
            echo "a mixin changed: it cannot be swapped in. Use stop and start" >&2; rm -f "$stamp.new"; exit 1
        fi
        script=$(mktemp)
        while IFS= read -r file; do
            class=${file#build/classes/java/main/}
            class=${class%.class}
            printf 'redefine %s %s\n' "${class//\//.}" "$ROOT/$file" >> "$script"
        done <<< "$changed"
        # A class the server has not loaded yet answers with an error here: harmless, it loads from build/classes when first used.
        out=$( { sleep 0.7; cat "$script"; sleep 0.8; echo quit; } | jdb -attach 127.0.0.1:$port 2>&1 )
        rm -f "$script"
        if grep -qiE 'not implemented|hierarchy|verify|format error|unsupported' <<< "$out"; then
            grep -iE 'not implemented|hierarchy|verify|format error|unsupported' <<< "$out" | head -5
            echo "this change cannot be swapped in: use stop and start" >&2
            rm -f "$stamp.new"
            exit 1
        fi
        if grep -q 'Unable to attach\|Connection refused' <<< "$out"; then echo "could not attach to the server: use stop and start" >&2; exit 1; fi
        echo "swapped $(wc -l <<< "$changed") classes"
    fi
    mv "$stamp.new" "$stamp"
    [ "$cmd" = run ] || exit 0
    from=$(($(stat -c %s "$log") + 1))
    mkdir -p "$dir/warm"
    printf '%s\n' "$filter" > "$dir/warm/request.tmp" && mv "$dir/warm/request.tmp" "$dir/warm/request"
    new() { tail -c +"$from" "$log"; }
    # A held batch can take minutes; fifteen is far past any.
    until new | grep -aq "VR_WARM done\|VR_WARM none"; do
        warm || { echo "the server ended during the run, see $log" >&2; new | grep -a "Exception\|Caused by" | head -5 | cut -c1-"$width" >&2; exit 1; }
        [ $SECONDS -lt 900 ] || { echo "no summary after 900 s (a test may hang the server): stop it, see $log" >&2; exit 1; }
        sleep 0.3
    done
    sleep 0.3
    if new | grep -aq "VR_WARM none"; then
        echo "no registered test matches '$filter': the other suite, a restart test or a benchmark, or a test added since start (stop and start)" >&2
        exit 1
    fi
    new | grep -aE "required tests|failed at|VR_WARM start" | grep -v "DEBUG\|WARN" | sed 's/.*VR_WARM start: /warm run: /; s/ (.* chunks loaded.*//' | cut -c1-"$width" | head -12
    new | grep -a "VR_TEST_TIME" | sed 's/.*VR_TEST_TIME //' | sort -rn | head -5
    echo "warm run took ${SECONDS}s"
    if ! new | grep -aq "required tests passed"; then
        echo "a failure here can come from what an earlier warm run left (the mod's static state, saved level data): confirm it with tools/gametest.sh $suite before believing it"
        exit 1
    fi
    ;;
status)
    if warm; then echo "warm $suite server up: pid $(pid), debug port $port"; else echo "no warm $suite server"; exit 1; fi
    ;;
stop)
    warm || { echo "no warm $suite server"; exit 0; }
    pid | xargs -r kill
    for _ in $(seq 1 20); do [ -z "$(pid)" ] && break; sleep 0.5; done
    pid | xargs -r kill -9
    echo "stopped"
    ;;
*)
    sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'
    exit 2
    ;;
esac

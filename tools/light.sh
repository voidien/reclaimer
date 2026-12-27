#!/usr/bin/env bash
# Runs a light job: one at a time on this machine, but beside a heavy one (tools/heavy.sh). A compile, the fast unit tests, a unit-only
# fault or a tool's own test then need not wait ten minutes behind a verify or a full CI run (the owner's answer of 2026-11-11; the
# faults and tool tests: n1201c-heavy-light-lane, built 2026-12-02).
#
#   tools/light.sh ./gradlew compileJava -q
#   tools/light.sh ./gradlew compileTestJava fastTest -q
#   tools/light.sh tools/fault.py "unit *FooTest" src/.../Foo.java 'old' 'new'
#   tools/light.sh python3 tools/test_fault.py
#
# Light means one of three things, and anything else is refused: it starts a game or a full build, which is what ran this machine out
# of memory (docs/machine.md), and belongs in tools/heavy.sh.
#   1. ./gradlew with only these tasks: compileJava, compileTestJava, classes, testClasses, fastTest, slowUnitTest (the unit tests fastTest
#      leaves out, about 30 s; --rerun only when fastTest is the one task).
#   2. tools/fault.py (or python3 tools/fault.py) when every fault is a "unit" or "tool" one and no unit filter may match a class
#      fastTest leaves out: `fault.py --lane` reads the command line
#      as a run would and says so, and each tool target's command must be a tool test of the list below. The run gets
#      VR_LIGHT_LANE=1, so its unit faults run on fastTest, which boots no game.
#   3. One tool test from the list below: python3 tools/test_NAME.py, tools/test_NAME.py, tools/test_NAME.sh or bash tools/test_NAME.sh.
# Beside a heavy job in the same checkout the two share its build directory, and once broke each other's compile (2026-12-05), so a light
# job waits while the heavy lock's holder runs in this checkout (its folder is this checkout's top or under it), before it takes the light
# lock, so other light jobs pass it meanwhile (n1205f-idea-light-lane-same-checkout). The gain is in another worktree. A light job run from
# inside a heavy one (VR_HEAVY_HELD=1: a verify's tool tests, ship.sh's spots-first) never waits, for it would wait on itself.
#
# Beside a heavy job in any checkout it also waits until 5 GB (VR_LIGHT_MEM_GB, whole GB) are available: a landing, a verify and the unit tests
# at once, beside another program's 20 GB, ran the machine out of memory and ended the session (2026-12-23).
#
# The lock is /tmp/void-reclaimer-light.lock; flock -o keeps it out of the command, as in tools/heavy.sh. The heavy lock is read as
# tools/heavy.sh --queue reads it (VR_HEAVY_LOCK, VR_HEAVY_PROC_LOCKS), never taken.
set -u
lock=${VR_LIGHT_LOCK:-/tmp/void-reclaimer-light.lock}
heavy_lock=${VR_HEAVY_LOCK:-/tmp/void-reclaimer-heavy.lock}
proc_locks=${VR_HEAVY_PROC_LOCKS:-/proc/locks}
meminfo=${VR_HEAVY_MEMINFO:-/proc/meminfo}
mem_gb=${VR_LIGHT_MEM_GB:-5}

# The tool tests that start no real Gradle, game or client (each read on 2026-12-02; the six that name gradlew run a stand-in for it or
# only read a script's text; the three test_mission_*.py start a local web server on port 0 and node, read the repo's files and write only to
# their own temp folders; test_look_lib.sh stubs quick.sh and xt.py, 2026-12-04; test_mission_look.py starts one headless Chromium shell
# (no game, about 150 MB) for a few seconds beside a local web server on port 0, and writes only to its own temp folders, 2026-12-04;
# test_mission_phone_width.py starts one headless Chromium shell for about a minute on a local web server on port 0, writes only to its own temp
# folder and its shots (n1204l-i-phone-width-look, 2026-12-04);
# test_mission_sections.py is pure: temp folders only, and a read-only git log over HEAD and origin/main, 2026-12-04).
# test_ci_post.py starts a local HTTP server on port 0, runs ci_post.py as a child and writes only to its own temp folders (2026-12-04).
# test_spots_first.sh works in its own temp git repo with a stand-in for the light run and a temp heavy lock (2026-12-06).
# test_region_stats.py writes and reads only its own temp folders (2026-12-10).
# test_lagproxy.py starts an echo server and lagproxy.py's proxy on free local ports in its own process, for under a second (2026-12-11).
# test_playtest_report.py writes small CSV and JSON files to its own temp folder and runs the report on them (2026-12-11).
# test_check_held.py is pure but for running mp.sh's usage and check_held.py's --help, which start nothing (2026-12-11).
# test_check_pick.py is pure but for running mp.sh's usage and check_pick.py's --help, which start nothing (2026-12-13).
# test_mod_wiki.py reads the repo and writes its pages only to a temporary folder (2026-12-14).
# test_parked_report.py makes its git repositories and worktrees in a temporary folder and starts nothing (2026-12-15).
# test_look_regress.py is pure but for small PNGs it writes to its own temp folder; a stand-in comparer, no client (2026-12-15).
# test_perf_ab.py is pure but for temp folders, a made-up bench history and perf-ab.sh's flag refusal, which never queues a hold (2026-12-16).
# test_quick_wait.py runs quick.sh in its own temp folder beside stand-ins for xt.py and ImageMagick; no game, display or Gradle (2026-12-16).
# test_found_scripts.py is pure but for a temp folder of its own and reading the repo's scripts and docs (2026-12-18).
# test_ab_swap.py works in its own temp git repository with stand-ins for quick.sh and perf-sweep.sh; no game, display or Gradle (2026-12-18).
# test_pace.py reads made-up recipes and one small sample file; no jars, game or Gradle (2026-12-20).
# test_quick_leftovers.py runs quick.sh in its own temp folder beside stand-ins for the game and ps; no game, display or Gradle (2026-12-22).
# A new tool test is heavy until it is read and added here.
LIGHT_TOOL_TESTS="test_ab_swap.py test_bench_report.py test_ci_due.py test_ci_post.py test_ci_lanes.sh test_ci_reset.py test_client_probe.sh test_config_stale_check.py
test_datagen_cache.py test_fault.py test_found_scripts.py test_fresh_world.py test_gametest.sh test_heavy.sh test_ideas_built.py test_install_mods.sh
test_check_held.py test_check_pick.py test_known_issues.py test_lagproxy.py test_land.sh test_light.sh test_long_lines.py test_look_lib.sh test_look_regress.py test_mission_collect.py test_mission_server.py
test_mission_look.py test_mission_phone_width.py test_mission_sections.py test_mod_wiki.py test_wiki_look.py test_mission_summaries.py test_mission_timeline.py test_mods_refusals.py test_pace.py test_parked_report.py test_perf_ab.py test_plan_progress.py test_playtest_report.py test_progress_fold.py
test_progression.py test_pseudo_locale.py test_quick_gui.py test_quick_idle.py test_quick_leftovers.py test_quick_wait.py test_reachability.py test_region_stats.py test_restart_batch.sh test_run_log.py
test_ship.sh test_spots_first.sh test_stretch_status.py test_verified.sh test_verify_order.py test_warm_weight.sh"

usage() {
    echo "usage: tools/light.sh ./gradlew [compileJava|compileTestJava|classes|testClasses|fastTest|slowUnitTest]... [-flags]" >&2
    echo "       tools/light.sh [python3] tools/fault.py FAULTS   (unit and tool faults only)" >&2
    echo "       tools/light.sh [python3|bash] tools/test_NAME.py|.sh [ARGS]   (a tool test on light.sh's list)" >&2
}

# Whether "$@" runs one listed tool test: an interpreter that fits its kind, if any, then its path under tools/, then any arguments.
light_tool_test() {
    local runner="" path=$1
    case "$1" in
        python3|python|bash|sh) runner=$1; path=${2:-} ;;
    esac
    case "$path" in
        tools/test_*|./tools/test_*|*/tools/test_*) ;;
        *) return 1 ;;
    esac
    local name=${path##*/}
    case "$runner:$name" in
        python3:*.py|python:*.py|bash:*.sh|sh:*.sh|:*.py|:*.sh) ;;
        *) return 1 ;;
    esac
    case " $(echo $LIGHT_TOOL_TESTS) " in
        *" $name "*) return 0 ;;
    esac
    return 1
}

# The process holding the heavy lock, from the kernel's table of locks (a line naming the lock file's inode, held, not waited for, by a
# process that has the lock file open), or nothing. As tools/heavy.sh's lock_table, without its fallback for a process it cannot read:
# such a job is not this user's, so not in this checkout.
heavy_holder() {
    local heavy_lock=${1:-$heavy_lock} inode pid f
    [ -r "$proc_locks" ] && inode=$(stat -L -c '%i' "$heavy_lock" 2>/dev/null) || return 0
    for pid in $(awk -v inode="$inode" '$2 != "->" { for (i = 3; i <= NF; i++) if ($i ~ ("^[0-9a-f]+:[0-9a-f]+:" inode "$")) { print $(i - 1); break } }' "$proc_locks"); do
        for f in "/proc/$pid/fd"/*; do
            if [ "$f" -ef "$heavy_lock" ]; then
                echo "$pid"
                return 0
            fi
        done
    done
}

# Waits while the heavy lock's holder runs in this checkout.
wait_heavy_here() {
    [ "${VR_HEAVY_HELD:-}" = 1 ] && return 0
    local root pid dir said=""
    root=$(git rev-parse --show-toplevel 2>/dev/null) || root=$PWD
    while pid=$(heavy_holder) && [ -n "$pid" ] && dir=$(readlink "/proc/$pid/cwd" 2>/dev/null); do
        case "$dir/" in "$root"/*) ;; *) return 0 ;; esac
        if [ -z "$said" ]; then
            echo "light.sh: waiting for the heavy job in this checkout to finish (pid $pid): the two would share its build directory" >&2
            said=1
        fi
        sleep "${VR_LIGHT_POLL:-2}"
    done
}

# Waits while a heavy job runs in either slot and less memory is free than a light job may need. With no heavy job it goes at once: nothing
# would give the memory back. Goes too when the memory cannot be read.
wait_memory() {
    [ "${VR_HEAVY_HELD:-}" = 1 ] && return 0
    local kb said=""
    while kb=$(awk '$1 == "MemAvailable:" { print $2; exit }' "$meminfo" 2>/dev/null) && [ -n "$kb" ] && [ "$kb" -lt $((mem_gb * 1048576)) ] \
            && [ -n "$(heavy_holder; heavy_holder "$heavy_lock.2")" ]; do
        if [ -z "$said" ]; then
            echo "light.sh: waiting for memory: $((kb / 1024)) MB available beside a heavy job, a light one wants $mem_gb GB" >&2
            said=1
        fi
        sleep "${VR_LIGHT_POLL:-2}"
    done
}

run_light() {
    wait_heavy_here
    wait_memory
    flock -n "$lock" true 2>/dev/null || echo "light.sh: waiting for another light job to finish" >&2
    exec flock -o "$lock" "$@"
}

if [ $# -eq 0 ]; then
    usage
    exit 2
fi

# 2. A fault run: fault.py decides its lane, light.sh checks each tool target's command.
fault=()
case "$1" in
    fault.py|*/fault.py) fault=("$1") ;;
    python3|python) case "${2:-}" in fault.py|*/fault.py) fault=("$1" "$2") ;; esac ;;
esac
if [ ${#fault[@]} -gt 0 ]; then
    rest=("${@:$((${#fault[@]} + 1))}")
    if ! said=$("${fault[@]}" --lane "${rest[@]}"); then
        echo "light.sh: fault.py --lane refused this command line (above); nothing ran" >&2
        exit 2
    fi
    if [ "$(head -n 1 <<< "$said")" != light ]; then
        echo "light.sh: a fault here starts a game (main, aero, restart or datagen), or its unit filter may match a class fastTest leaves out; use tools/heavy.sh for: $*" >&2
        exit 2
    fi
    while IFS= read -r line; do
        case "$line" in
            "tool "*)
                read -r -a words <<< "${line#tool }"
                if ! light_tool_test "${words[@]}"; then
                    echo "light.sh: the tool fault's command '${line#tool }' is not a light tool test (light.sh's list); use tools/heavy.sh" >&2
                    exit 2
                fi ;;
        esac
    done < <(tail -n +2 <<< "$said")
    export VR_LIGHT_LANE=1
    run_light "$@"
fi

# 3. A tool test on the list.
case "$1" in
    ./gradlew|gradlew|*/gradlew) ;;
    *)
        if light_tool_test "$@"; then
            run_light "$@"
        fi
        echo "light.sh: only ./gradlew compile and fastTest tasks, unit or tool faults and listed tool tests are light; use tools/heavy.sh for: $*" >&2
        exit 2 ;;
esac

# 1. ./gradlew with light tasks only.
tasks=0
fast=0
rerun=0
for arg in "${@:2}"; do
    case "$arg" in
        compileJava|compileTestJava|classes|testClasses) tasks=$((tasks + 1)) ;;
        fastTest) tasks=$((tasks + 1)); fast=$((fast + 1)) ;;
        slowUnitTest) tasks=$((tasks + 1)) ;;
        --rerun) rerun=1 ;;
        -q|--quiet|--offline|--console=*|--tests|-i|--info) ;;
        -P*|-D*|--*) echo "light.sh: '$arg' can change what the build does; use tools/heavy.sh" >&2; exit 2 ;;
        -*) ;;
        *)
            # The word after --tests is a test filter, not a task.
            if [ "${prev:-}" = "--tests" ]; then :; else
                echo "light.sh: '$arg' is not a light task; use tools/heavy.sh for: $*" >&2; exit 2
            fi ;;
    esac
    prev=$arg
done
if [ "$tasks" -eq 0 ]; then
    echo "light.sh: no task named (a bare ./gradlew runs the default tasks); use tools/heavy.sh" >&2
    exit 2
fi
if [ "$rerun" -eq 1 ] && [ "$tasks" -ne "$fast" ]; then
    # --rerun reruns the task it follows; on a compile it would throw away the incremental build for nothing.
    echo "light.sh: --rerun is light only with fastTest as the one task; use tools/heavy.sh" >&2
    exit 2
fi
run_light "$@"

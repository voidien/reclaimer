#!/usr/bin/env bash
# What CI ran on every code push to main, run here while the forge has no runner. It covers the build and unit tests, the tool
# tests, both GameTest suites with real chunk saves, the ship-cost bench beside its baseline (tools/bench.sh), every restart test CI ran
# and a check that datagen output is up to date. The
# tool tests and the restart tests are read from .github/workflows/build.yml, so the two can't drift. It runs in the reclaimer-ci worktree, on a fresh checkout
# of the commit with no worlds and no run folders, so to the tests it looks like a clean machine.
#
#   tools/ci-local.sh [--no-restart] [COMMIT]     COMMIT is origin/main by default; --no-restart skips the main restart tests
#
# The restart tests are three quarters of the run (about 40 s each), so the ones whose first half ends normally run as one
# pair of servers for each suite (tools/restart-batch.sh, the list tools/restart-batch.txt: about 45 s for the 10 main ones), and they
# run in two lanes side by side where
# tools/test-slots.sh says there is room: lane 1 in the reclaimer-ci worktree, lane 2 in reclaimer-ci2, which the run makes on its
# first need. Each lane has its own build/ and run/: two runs in one checkout share a world, a lock and the run-config files in
# build/moddev. tools/ci-lanes.sh splits the tests. VR_CI_LANES=1 runs them in a row, as before; VR_CI_LANES=3 uses a third
# worktree (reclaimer-ci3), and so on, up to the machine's slots. The main GameTest suite runs in those lanes too (-PgametestLane=N/M,
# `GameTestFilter.inLane`: a batch kept whole, the default batch cut by class), each lane with a 6 GB heap (VR_CI_LANE_HEAP); with one
# lane, a machine with one slot, it runs whole with the 10 GB heap, as it always did. The Aeronautics suite stays whole: its 216 tests
# are few classes (a cut was 37 and 179 tests) and a lane of 179 ran out of a 6 GB heap on its default batch of 50 ships.
#
# One line per step; a failure's log is build/ci-<step>.log in the worktree it ran in. Exit status 0 means main is green. One heavy job
# at a time on the desktop: run nothing else beside it.
#
# The run's result is also kept in build/ci-last.txt in the CI worktree, one line that tools/stretch-status.sh shows (the owner,
# 2026-11-16, p1116-ci-result-file): "running on COMMIT since TIME" from the start, then "green" or "red" on the commit, the seconds
# and the steps that failed. A run cut off before its end leaves "running" with its lock free, which tools/stretch-status.sh calls stopped.
set -u
here="$(cd "$(dirname "$0")/.." && pwd)"
restart=1
if [ "${1:-}" = "--no-restart" ]; then restart=0; shift; fi
ci=${VR_CI_WORKTREE:-$(dirname "$here")/reclaimer-ci}
[ -d "$ci" ] || { echo "no CI worktree at $ci: make one with git worktree add --detach $ci origin/main" >&2; exit 2; }
cd "$ci" || exit 2
mkdir -p build
exec 8>build/ci.lock
flock -n 8 || { echo "tools/ci-local.sh is already running in $ci" >&2; exit 2; }
git fetch -q origin || { echo "could not fetch origin" >&2; exit 4; }
commit=$(git rev-parse -q --verify "${1:-origin/main}^{commit}") || { echo "no commit ${1:-origin/main}" >&2; exit 2; }
[ -z "$(git status --porcelain --untracked-files=no)" ] || { echo "$ci has local changes: it is for CI runs only" >&2; exit 2; }
git checkout -q --detach "$commit" || exit 2
# A clean machine: CI started every job with no run folders and so no worlds, configs or saves.
rm -rf run run-aero
echo "CI run on $(git log -1 --format='%h %s' "$commit" | cut -c1-90)"
# The main GameTest suite runs in one shuffled batch order, a new one each run, in place of the fixed order (the owner, 2026-11-27,
# after seed 6 found a placing told as another block): a test that leaves something behind for a later batch then shows here, not
# months later inside an unrelated PR. The seed is printed first, kept in build/ci-last.txt and written into the record
# (tools/ci_reset.py --seed). VR_CI_SEED=N runs the order of seed N again. A commit from before 74e215d03 has no
# -PgametestShuffle and runs in the fixed order whatever is said here.
seed=${VR_CI_SEED:-$(( (RANDOM << 15) | RANDOM ))}
case "$seed" in ''|*[!0-9-]*) echo "VR_CI_SEED wants a whole number, not $seed" >&2; exit 2 ;; esac
echo "batch order: the main GameTest suite shuffled, seed $seed (this order again: VR_CI_SEED=$seed tools/ci-local.sh $(git rev-parse --short "$commit"))"
start=$SECONDS
failed=0
failed_steps=
result_file=$PWD/build/ci-last.txt
note_result() { printf '%s\n' "$*" > "$result_file.tmp" && mv -f "$result_file.tmp" "$result_file"; }
started=$(date '+%Y-%m-%d %H:%M')
scope=$([ "$restart" = 1 ] || echo ", no main restart tests")
note_result "running on $(git rev-parse --short "$commit") since $started$scope"

# A line per step in the shared run log (tools/run_log.py), from this script's own checkout: the commit under test may be older than the tool.
# $here was found before the cd into the CI worktree, so a relative $0 (tools/ci-local.sh) still names this checkout.
run_log_tool=$here/tools/run_log.py
# The result also goes to Mission Control's inbox (tools/ci_post.py, ci-post-result), from this script's own checkout like run_log_tool.
ci_post_tool=$here/tools/ci_post.py
# The batch-order seed goes on the main suite's lines (the steps named gametests...) and on the whole run's line: the other steps are not shuffled.
run_log() {
    [ -f "$run_log_tool" ] || return 0
    local shuffled=
    case "$1" in gametests*) shuffled=$seed ;; esac
    VR_SHUFFLE="$shuffled" python3 "$run_log_tool" append ci "$1" "$2" "$3" "build/ci-$1.log" --sha "$commit" || true
}
step() { # name command...   runs in the current directory, which is the worktree whose build/ gets the log
    local name=$1 at=$SECONDS out detail
    shift
    if "$@" > "build/ci-$name.log" 2>&1 8>&-; then
        echo "ok    $name $((SECONDS - at))s"
        run_log "$name" ok "$((SECONDS - at))"
    else
        out="FAIL  $name $((SECONDS - at))s, see $PWD/build/ci-$name.log"
        run_log "$name" fail "$((SECONDS - at))"
        detail=$(grep -aE "failed at|failed in game tick|FAILED|error:|What went wrong|tests? failed|^restart-batch" "build/ci-$name.log" | grep -v "DEBUG\|WARN" | cut -c1-200 | head -5)
        [ -z "$detail" ] || out+=$'\n'$detail
        echo "$out"
        failed=1
        failed_steps+=" $name"
        return 1
    fi
}

# The lanes of the restart tests. Lane 1 is the CI worktree; lane N is the same path with N on the end (reclaimer-ci2).
lane_dir() { if [ "$1" = 1 ]; then echo "$ci"; else echo "$ci$1"; fi; }

# A lane beside the first: its own worktree on the same commit, with no worlds, compiled (from Gradle's build cache, so in seconds).
prepare_lane() { # directory
    local dir=$1
    if [ ! -d "$dir" ]; then
        git worktree prune
        git worktree add -q --detach "$dir" "$commit" || return 1
    fi
    cd "$dir" || return 1
    [ -z "$(git status --porcelain --untracked-files=no)" ] || { echo "$dir has local changes: it is for CI runs only"; return 1; }
    git checkout -q --detach "$commit" || return 1
    rm -rf run run-aero
    mkdir -p build
    ./gradlew classes
}

# One lane's restart tests, one after another, in that lane's worktree. The status says whether any failed.
restart_lane() { # lane
    local lane=$1 suite name rc=0
    cd "$(lane_dir "$lane")" || return 1
    while read -r suite name; do
        if [ "$suite" = batch ]; then
            step "restart-batch-$name" tools/restart-batch.sh "$name" || rc=1
        elif [ "$suite" = aero ]; then
            step "aero-restart-$name" tools/restart-test.sh aero "$name" || rc=1
        else
            step "restart-$name" tools/restart-test.sh main "$name" || rc=1
        fi
    done < <("$here/tools/ci-lanes.sh" "${aero_only[@]}" "${batch[@]}" "$lanes" "$lane" "$workflow")
    return $rc
}

lanes=${VR_CI_LANES:-2}
case "$lanes" in ''|*[!0-9]*|0) lanes=1 ;; esac
slots=$("$here/tools/test-slots.sh")
[ "$lanes" -le "$slots" ] || lanes=$slots
[ "$restart" = 1 ] || lanes=1
prepared=()
for lane in $(seq 2 "$lanes"); do
    ( prepare_lane "$(lane_dir "$lane")" ) > "build/ci-prepare-lane$lane.log" 2>&1 8>&- &
    prepared+=($!)
done

datagen() {
    timeout 300 ./gradlew runData --stacktrace || return 1
    git diff --exit-code --stat -- src/generated
}

# The tool tests are the lines of build.yml's "Tool tests" step, so a test added there runs here too.
tools=$(awk '/name: Tool tests/{t=1; next} t&&/run: \|/{r=1; next} r&&/^ *- (name|uses):/{exit} r&&NF{sub(/^ +/, ""); print}' .github/workflows/build.yml)
[ -n "$tools" ] || { echo "FAIL  tools: no \"Tool tests\" step found in .github/workflows/build.yml"; failed=1; failed_steps+=" tools"; }

# A lane whose worktree could not be made leaves everything to lane 1: a slower answer, not none.
wait_prepared() {
    local pid
    for pid in "${prepared[@]}"; do
        wait "$pid" || { echo "warn  a lane could not be prepared (build/ci-prepare-lane*.log): everything runs in lane 1"; lanes=1; }
    done
    prepared=()
}

# The main GameTest suite. One lane runs it whole, as it always did. Several run it cut into shares (-PgametestLane=N/M), side by side,
# each in its own worktree with its own world: a lane beside the first runs in a subshell, so its failed steps are named in its own
# output, not here. A step is "NAME" for one lane, "NAME-laneN" for several.
gametest_suite() { # name task bound (the main suite only: see the header)
    local name=$1 task=$2 bound=$3 lane pid pids=()
    if [ "$lanes" = 1 ]; then
        step "$name" tools/timed.sh "$bound" moddev/gameTest ./gradlew "$task" -PgametestHeap=10G -PgametestChunkSaves -PgametestShuffle="$seed" --stacktrace
        return
    fi
    for lane in $(seq 2 "$lanes"); do
        ( cd "$(lane_dir "$lane")" && step "$name-lane$lane" tools/timed.sh "$bound" moddev/gameTest ./gradlew "$task" \
            -PgametestHeap="${VR_CI_LANE_HEAP:-6G}" -PgametestChunkSaves -PgametestLane="$lane/$lanes" -PgametestShuffle="$seed" --stacktrace ) 8>&- &
        pids+=($!)
    done
    step "$name-lane1" tools/timed.sh "$bound" moddev/gameTest ./gradlew "$task" \
        -PgametestHeap="${VR_CI_LANE_HEAP:-6G}" -PgametestChunkSaves -PgametestLane="1/$lanes" -PgametestShuffle="$seed" --stacktrace
    for pid in "${pids[@]}"; do wait "$pid" || { failed=1; failed_steps+=" $name (in another lane)"; }; done
}

step build ./gradlew build --stacktrace
[ -z "$tools" ] || step tools bash -euc "$tools"
wait_prepared
gametest_suite gametests runGameTestServer 1500
step datagen datagen
step aeronautics tools/timed.sh 900 moddev/gameTest ./gradlew runGameTestAeronautics -PgametestHeap=10G -PgametestChunkSaves --stacktrace
# The ship-cost bench (i088, the owner's yes of 2026-11-13): the six cases beside their baseline. A slow number is marked "look", not red.
step bench tools/bench.sh && grep -a '^bench' build/ci-bench.log | sed 's/^/      /'
# The restart tests: every Aeronautics one from the workflow's steps and every one in the main job's matrix, read and split between
# the lanes by tools/ci-lanes.sh, so a test added to the workflow runs here too.
workflow=$ci/.github/workflows/build.yml
aero_only=()
[ "$restart" = 1 ] || { aero_only=(--aero-only); echo "skip  main restart tests (--no-restart)"; }
# The ones that end normally run as one pair of servers a suite (tools/restart-batch.sh), the rest one pair each. A commit from before
# tools/restart-batch.txt has no batch, and all of them run one pair each, as then.
batch=()
[ ! -r "$ci/tools/restart-batch.txt" ] || batch=(--batch "$ci/tools/restart-batch.txt")
plan=$("$here/tools/ci-lanes.sh" "${aero_only[@]}" "${batch[@]}" 1 1 "$workflow")
tests=$("$here/tools/ci-lanes.sh" "${aero_only[@]}" 1 1 "$workflow" | grep -c .)
if [ "$restart" = 1 ] && ! grep -qE '^(main |batch main$)' <<< "$plan"; then
    echo "FAIL  restart: no main restart tests found in .github/workflows/build.yml"
    failed=1
    failed_steps+=" restart"
fi
restart_at=$SECONDS
lane_pids=()
for lane in $(seq 2 "$lanes"); do
    ( restart_lane "$lane" ) 8>&- &
    lane_pids+=($!)
done
restart_lane 1 || failed=1
# A lane beside the first runs in a subshell, so its failed steps are named in its own output, not here.
for pid in "${lane_pids[@]}"; do wait "$pid" || { failed=1; failed_steps+=" (a restart test in another lane)"; }; done
echo "      $tests restart tests in $lanes lane(s), $(grep -c . <<< "$plan") steps: $((SECONDS - restart_at))s"
git checkout -q -- src/generated 2>/dev/null
verdict=$([ "$failed" = 0 ] && echo green || echo red)
# Only a run of the whole scope is the suite "all", which the run log's readers count as a full run; one without the main restart tests is
# "all-no-restart" and posts as "ci-partial", so it can never stand for a passed full run (ci-post-result).
ci_scope=$([ "$restart" = 1 ] && echo all || echo no-restart)
[ ! -f "$run_log_tool" ] || VR_SHUFFLE="$seed" python3 "$run_log_tool" append ci "$([ "$restart" = 1 ] && echo all || echo all-no-restart)" "$([ "$failed" = 0 ] && echo ok || echo fail)" "$((SECONDS - start))" --sha "$commit" || true
# A post that fails never changes the exit status (it exits 0 and is cut off after 5 s); it prints one line.
[ ! -f "$ci_post_tool" ] || python3 "$ci_post_tool" --machine "$(hostname)" --result "$verdict" --commit "$(git rev-parse --short "$commit")" --seconds "$((SECONDS - start))" --seed "$seed" --scope "$ci_scope" --failed "$failed_steps" || true
note_result "$verdict on $(git rev-parse --short "$commit") in $((SECONDS - start)) s, from $started$scope, batch order seed $seed${failed_steps:+; failed:$failed_steps}"
# A red main suite in a shuffled order is a real failure: never run again until green. First the same order, then the fixed one
# (docs/testing.md, "A red run in a shuffled order").
case "$failed_steps" in *gametests*)
    echo "      the main suite failed in the order of seed $seed. Read build/ci-gametests*.log, then:"
    if [ "$lanes" = 1 ]; then
        echo "        the same order:   tools/gametest.sh --chunk-saves --shuffle $seed main"
        echo "        the fixed order:  tools/gametest.sh --chunk-saves main"
    else
        echo "        the same order:   tools/gametest.sh --chunk-saves --lane N/$lanes --shuffle $seed main   (N: the lane that failed)"
        echo "        the fixed order:  tools/gametest.sh --chunk-saves --lane N/$lanes main"
    fi
    echo "        failing only shuffled, it is an order-dependence bug: a known issue (a file in docs/known-issues/) with the seed and that command" ;;
esac
echo "done in $((SECONDS - start))s: main at $(git rev-parse --short "$commit") is $verdict"
exit $failed

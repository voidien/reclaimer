#!/usr/bin/env bash
# What CI ran on every code push to main, run here while the forge has no runner. It covers the build and unit tests, the tool
# tests, both GameTest suites with real chunk saves, every restart test CI ran and a check that datagen output is up to date. The
# tool tests and the restart tests are read from .github/workflows/build.yml, so the two can't drift. It runs in the reclaimer-ci worktree, on a fresh checkout
# of the commit with no worlds and no run folders, so to the tests it looks like a clean machine.
#
#   tools/ci-local.sh [--no-restart] [COMMIT]     COMMIT is origin/main by default; --no-restart skips the restart tests (about an hour)
#
# One line per step; a failure's log is build/ci-<step>.log in that worktree. Exit status 0 means main is green. One heavy job at a
# time on the desktop: run nothing else beside it.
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
start=$SECONDS
failed=0

step() { # name command...
    local name=$1 at=$SECONDS
    shift
    if "$@" > "build/ci-$name.log" 2>&1 8>&-; then
        echo "ok    $name $((SECONDS - at))s"
    else
        echo "FAIL  $name $((SECONDS - at))s, see $ci/build/ci-$name.log"
        grep -aE "failed at|failed in game tick|FAILED|error:|What went wrong|tests? failed" "build/ci-$name.log" | grep -v "DEBUG\|WARN" | cut -c1-200 | head -5
        failed=1
    fi
}

datagen() {
    timeout 300 ./gradlew runData --stacktrace || return 1
    git diff --exit-code --stat -- src/generated
}

# The tool tests are the lines of build.yml's "Tool tests" step, so a test added there runs here too.
tools=$(awk '/name: Tool tests/{t=1; next} t&&/run: \|/{r=1; next} r&&/^ *- (name|uses):/{exit} r&&NF{sub(/^ +/, ""); print}' .github/workflows/build.yml)
[ -n "$tools" ] || { echo "FAIL  tools: no \"Tool tests\" step found in .github/workflows/build.yml"; failed=1; }

step build ./gradlew build --stacktrace
[ -z "$tools" ] || step tools bash -euc "$tools"
step gametests tools/timed.sh 900 moddev/gameTest ./gradlew runGameTestServer -PgametestHeap=10G -PgametestChunkSaves --stacktrace
step datagen datagen
step aeronautics tools/timed.sh 900 moddev/gameTest ./gradlew runGameTestAeronautics -PgametestHeap=10G -PgametestChunkSaves --stacktrace
# Every Aeronautics restart test, read from the workflow's steps as the main suite's are read from its matrix.
for test in $(grep -o 'tools/restart-test\.sh aero [A-Za-z]*' .github/workflows/build.yml | awk '{print $3}'); do
    step "aero-restart-$test" tools/restart-test.sh aero "$test"
done
if [ "$restart" = 1 ]; then
    for test in $(awk '/^  restart:/{r=1} r&&/^ *- [A-Za-z]+$/{print $2} r&&/steps:/{exit}' .github/workflows/build.yml); do
        step "restart-$test" tools/restart-test.sh main "$test"
    done
else
    echo "skip  restart tests (--no-restart)"
fi
git checkout -q -- src/generated 2>/dev/null
echo "done in $((SECONDS - start))s: main at $(git rev-parse --short "$commit") is $([ "$failed" = 0 ] && echo green || echo red)"
exit $failed

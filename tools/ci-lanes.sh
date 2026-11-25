#!/usr/bin/env bash
# The restart tests of tools/ci-local.sh, split between its lanes. They are read from the workflow, as ci-local.sh always read them:
# the Aeronautics job's steps and the main job's matrix. Prints one lane's share as "suite name" lines, the Aeronautics tests first.
# Every LANES-th test belongs to a lane, so the lanes together hold each test once and no lane waits on another.
#
#   tools/ci-lanes.sh LANES LANE [WORKFLOW]              LANE is 1 to LANES; WORKFLOW is .github/workflows/build.yml
#   tools/ci-lanes.sh --aero-only LANES LANE [WORKFLOW]  only the Aeronautics tests (ci-local.sh --no-restart)
#   tools/ci-lanes.sh --batch FILE LANES LANE [WORKFLOW] the tests in FILE (tools/restart-batch.txt: the ones that end normally) leave
#                                                        the list, and a "batch SUITE" line stands for each suite's, first: one step,
#                                                        tools/restart-batch.sh SUITE, runs them as a single pair of servers
# The options go in either order, before LANES.
set -eu
aero_only=0
batch=
while :; do
    case "${1:-}" in
        --aero-only) aero_only=1; shift ;;
        --batch) batch=${2:?the batch list, a file}; shift 2 ;;
        *) break ;;
    esac
done
lanes=${1:?how many lanes}
lane=${2:?which lane, 1 to LANES}
file=${3:-.github/workflows/build.yml}
case "$lanes$lane" in *[!0-9]*) echo "ci-lanes.sh: LANES and LANE are numbers" >&2; exit 2 ;; esac
if [ "$lane" -lt 1 ] || [ "$lane" -gt "$lanes" ]; then echo "ci-lanes.sh: LANE is 1 to $lanes" >&2; exit 2; fi
[ -r "$file" ] || { echo "ci-lanes.sh: cannot read $file" >&2; exit 2; }
[ -z "$batch" ] || [ -r "$batch" ] || { echo "ci-lanes.sh: cannot read $batch" >&2; exit 2; }
tests=$({
    grep -o 'tools/restart-test\.sh aero [A-Za-z0-9_]*' "$file" | awk '{print "aero", $3}'
    [ "$aero_only" = 1 ] || awk '/^  restart:/{r=1} r&&/^ *- [A-Za-z0-9_]+$/{print "main", $2} r&&/steps:/{exit}' "$file"
})
if [ -n "$batch" ]; then
    # A "batch SUITE" line for each suite with a listed test in the workflow, then the tests that are not in a batch. The batch file's
    # own lines are "suite name"; the rest of it is comments.
    tests=$(awk '
        FILENAME == ARGV[1] { if ($1 !~ /^#/ && NF == 2) batched[$1 " " $2] = 1; next }
        { if ($0 in batched) { if (!seen[$1]++) units[++n] = "batch " $1 } else rest[++m] = $0 }
        END { for (i = 1; i <= n; i++) print units[i]; for (i = 1; i <= m; i++) print rest[i] }
    ' "$batch" - <<< "$tests")
fi
awk -v lanes="$lanes" -v lane="$lane" 'NF && (++k - 1) % lanes == lane - 1' <<< "$tests"

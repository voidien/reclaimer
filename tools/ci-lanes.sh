#!/usr/bin/env bash
# The restart tests of tools/ci-local.sh, split between its lanes. They are read from the workflow, as ci-local.sh always read them:
# the Aeronautics job's steps and the main job's matrix. Prints one lane's share as "suite name" lines, the Aeronautics tests first.
# Every LANES-th test belongs to a lane, so the lanes together hold each test once and no lane waits on another.
#
#   tools/ci-lanes.sh LANES LANE [WORKFLOW]              LANE is 1 to LANES; WORKFLOW is .github/workflows/build.yml
#   tools/ci-lanes.sh --aero-only LANES LANE [WORKFLOW]  only the Aeronautics tests (ci-local.sh --no-restart)
set -eu
aero_only=0
if [ "${1:-}" = "--aero-only" ]; then aero_only=1; shift; fi
lanes=${1:?how many lanes}
lane=${2:?which lane, 1 to LANES}
file=${3:-.github/workflows/build.yml}
case "$lanes$lane" in *[!0-9]*) echo "ci-lanes.sh: LANES and LANE are numbers" >&2; exit 2 ;; esac
if [ "$lane" -lt 1 ] || [ "$lane" -gt "$lanes" ]; then echo "ci-lanes.sh: LANE is 1 to $lanes" >&2; exit 2; fi
[ -r "$file" ] || { echo "ci-lanes.sh: cannot read $file" >&2; exit 2; }
{
    grep -o 'tools/restart-test\.sh aero [A-Za-z0-9_]*' "$file" | awk '{print "aero", $3}'
    [ "$aero_only" = 1 ] || awk '/^  restart:/{r=1} r&&/^ *- [A-Za-z0-9_]+$/{print "main", $2} r&&/steps:/{exit}' "$file"
} | awk -v lanes="$lanes" -v lane="$lane" '(NR - 1) % lanes == lane - 1'

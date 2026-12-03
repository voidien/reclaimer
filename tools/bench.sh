#!/usr/bin/env bash
# The ship-cost bench (i088): ShipCostBench's six cases and TickCostBench's parked big bodies (n1201d-bench-parked-baseline), then each
# printed beside this machine's baseline in tools/bench-baseline.json.
# A slow number is only marked "look" (a mean a third above its baseline), never a failure: this fails when a case did not run or broke.
# A run of the cases is also added to the bench history in the git common directory (tools/bench_report.py --history reads it).
#
#   tools/bench.sh            run the seven cases (about a minute), then report and add the run to the history
#   tools/bench.sh --report   only report, from build/gametest-main.log (the history is left as it is)
#
# Weekly on the T14: tools/bench-weekly.sh, from a systemd user timer (tools/systemd/). In CI: a step of tools/ci-local.sh.
set -u
cd "$(dirname "$0")/.."
cases=quietSpaceBench,aBigStationBench,aRockFieldBench,aShuttleThroughAFrameBench,aStationWithMachinesBench,everyHeavyCaseBench,parkedBigBodiesBench
if [ "${1:-}" = "--report" ]; then
  exec python3 tools/bench_report.py build/gametest-main.log
fi
tools/gametest.sh main "$cases" || exit 1
exec python3 tools/bench_report.py build/gametest-main.log --record

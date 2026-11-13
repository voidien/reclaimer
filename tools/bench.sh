#!/usr/bin/env bash
# The ship-cost bench (i088): ShipCostBench's six cases, then each printed beside tools/bench-baseline.json. A slow number is only
# marked "look" (a mean a third above its baseline), never a failure: this fails when a case did not run or broke.
#
#   tools/bench.sh            run the six cases (about a minute), then report
#   tools/bench.sh --report   only report, from build/gametest-main.log
#
# Weekly on the T14: tools/bench-weekly.sh, from a systemd user timer (tools/systemd/). In CI: a step of tools/ci-local.sh.
set -u
cd "$(dirname "$0")/.."
cases=quietSpaceBench,aBigStationBench,aRockFieldBench,aShuttleThroughAFrameBench,aStationWithMachinesBench,everyHeavyCaseBench
if [ "${1:-}" != "--report" ]; then
  tools/gametest.sh main "$cases" || exit 1
fi
exec python3 tools/bench_report.py build/gametest-main.log

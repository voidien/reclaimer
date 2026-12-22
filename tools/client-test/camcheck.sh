#!/usr/bin/env bash
# The camera check (/vrclient camcheck, client/debug/CamCheck) in the headless test client: starts it, puts a Drone in creative at the
# arena, high over the floor, runs the cases and prints their [camcheck] lines; the CSVs stay in run/void_reclaimer/camcheck/. Run it in
# the branch's own worktree under tools/heavy.sh, with no client running (it starts and stops its own):
#
#   tools/heavy.sh tools/client-test/camcheck.sh            # every case
#   tools/heavy.sh tools/client-test/camcheck.sh turn,roll  # those cases
#   tools/heavy.sh tools/client-test/camcheck.sh sweep helm # a case over Drone and Colossus, first and third person, three cursor rates
#   tools/heavy.sh tools/client-test/camcheck.sh sweep ship-spin@colossus # one case's sweep on one body (drone or colossus): about 5 minutes
#
# CAMCHECK_WAIT is the seconds it waits for the run (240, a sweep 2400).
# Exit 0 when every case said PASS, 1 when one said WARN or ABORTED, 2 when the run never finished.
source "$(dirname "${BASH_SOURCE[0]}")/look_lib.sh"
cases=${*:-all}
case "$cases" in sweep*) wait=${CAMCHECK_WAIT:-2400} ;; *) wait=${CAMCHECK_WAIT:-240} ;; esac
look_init camcheck || exit 2
$Q start || exit 2
look_sleep 15
$Q safe
$Q cmd "/void_reclaimer body preset @s drone"
$Q cmd "/tp @s ~ ~25 ~"
look_sleep 3
mark=$(stat -c %s build/client-test.log)
$Q cmd "/vrclient camcheck $cases"
for _ in $(seq 1 "$wait"); do
    tail -c +"$((mark + 1))" build/client-test.log | grep -aq '\[camcheck\] done:' && break
    look_sleep 1
done
lines=$(tail -c +"$((mark + 1))" build/client-test.log | grep -a '\[camcheck\]' | grep -av '\[CHAT\]' | sed 's/.*\[camcheck\] //')
echo "$lines"
grep -q '^done:' <<<"$lines" || { echo "camcheck.sh: the run never finished" >&2; exit 2; }
grep -q ': \(WARN\|ABORTED\)' <<<"$lines" && exit 1
exit 0

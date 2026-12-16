#!/usr/bin/env bash
# A before/after perf check in one command (perf-ab, the owner's yes of 2026-12-15): the server tick bench (tools/bench.sh) and the frame
# sweep (tools/client-test/perf-sweep.sh, in the GPU test client) at two commits, run in turns, then tools/perf_ab.py's table.
#
#   tools/perf-ab.sh [--runs N] [--bench-only|--sweep-only|--from-history] [--scenes a,b] BEFORE AFTER
#   tools/perf-ab.sh [--runs N] --stress [--cases tris,shapes,moving] BEFORE AFTER
#
# --stress runs only the display API's worst cases instead (tools/client-test/display-stress.sh, the owner's yes of 2026-12-16): each run
# starts that worktree's test client on a copy of the test world (never vrtest itself), runs display-stress.lua's cases on a pocket
# computer and keeps each case's /vrclient framecost table in before/stress-N/CASE-frame.txt; the table then has the AR rows (the AR
# stage, its builds and its uploads, mean and worst, µs a frame) with the same verdict. --cases picks from none, tris, shapes, moving.
#
# --from-history runs only the sweep and takes the bench half from the bench history (`tools/perf_ab.py --from-history`): every bench run
# at either commit on this machine, perf-ab's, CI's and the weekly bench's alike, so the half that needs no client costs no time.
#
# BEFORE and AFTER are any git refs. Each is checked out in a detached worktree: one already at that commit, clean and detached (not the
# primary checkout, not this one) is reused; else ~/Projects/reclaimer-perfab-<short hash> is made, and a folder of that name that is
# not a worktree at that commit is refused (VR_PERFAB_PARENT moves where they go). The runs alternate ABBA (before after, after before,
# ...; N runs a side, 3 by default), so drift over the hour lands on both sides alike. The whole check is one job through tools/heavy.sh,
# taking the whole machine (VR_HEAVY_WHOLE=1: nothing runs beside a timing or between two runs): a bench run is `tools/bench.sh` in that worktree (its run is
# added to the bench history under its commit); a sweep run starts that worktree's test client (VR_GPU=1 unless VR_GPU is set, so
# `VR_GPU= tools/perf-ab.sh ...` draws on the CPU), runs perf-sweep.sh (just --scenes when given) and stops the client. A run that fails
# is said and left out of the table. The logs and the sweeps go to build/perf-ab/<time>/ in this checkout (before/bench-1.log,
# the run's GameTest log, bench-1.out, bench.sh's report, before/sweep-1/, ...), with refs.txt and order.txt; `python3 tools/perf_ab.py FOLDER` prints the table again. A run of 3 a side, both
# parts, takes about 20 minutes once it holds the machine.
set -u
cd "$(dirname "$0")/.."
ROOT=$PWD
args=("$@")
runs=3 bench=1 sweep=1 scenes="" history=0 stress=0 cases=""
usage() { sed -n '2,/^set -u$/p' "$0" | sed '$d' | sed 's/^# \?//' >&2; exit 2; }
while [ $# -gt 0 ]; do
    case "$1" in
        --runs) [[ "${2:-}" =~ ^[1-9][0-9]*$ ]] || usage; runs=$2; shift 2 ;;
        --bench-only) sweep=0; shift ;;
        --sweep-only) bench=0; shift ;;
        --from-history) history=1; shift ;;
        --scenes) [ -n "${2:-}" ] || usage; scenes=$2; shift 2 ;;
        --stress) stress=1; shift ;;
        --cases) [ -n "${2:-}" ] || usage; cases=$2; shift 2 ;;
        -*) usage ;;
        *) break ;;
    esac
done
[ $# -eq 2 ] || usage
# Said before the hold is queued: a wrong pair of flags waits for nothing.
if [ $stress -eq 1 ]; then
    [ $bench -eq 1 ] && [ $sweep -eq 1 ] && [ $history -eq 0 ] && [ -z "$scenes" ] \
        || { echo "--stress runs only the display stress: no --bench-only, --sweep-only, --from-history or --scenes with it" >&2; exit 2; }
    for c in ${cases//,/ }; do
        case "$c" in none|tris|shapes|moving) ;; *) echo "--cases: no case $c (none, tris, shapes, moving)" >&2; exit 2 ;; esac
    done
    bench=0 sweep=0
elif [ -n "$cases" ]; then
    echo "--cases goes with --stress" >&2; exit 2
fi
if [ $history -eq 1 ]; then
    [ $sweep -eq 1 ] || { echo "--from-history and --bench-only: the bench comes from the history, nothing left to run" >&2; exit 2; }
    bench=0
fi
# The whole check is one whole-machine hold: runs queued one by one waited 20 to 40 minutes each behind other sessions' jobs, and
# whatever ran between them (a Gradle daemon, a client) was noise in the next timing.
if [ -z "${VR_HEAVY_HELD:-}" ]; then
    exec env VR_HEAVY_WHOLE=1 "$ROOT/tools/heavy.sh" "$ROOT/tools/perf-ab.sh" "${args[@]}"
fi
[ $bench -eq 1 ] || [ $sweep -eq 1 ] || [ $stress -eq 1 ] || { echo "--bench-only and --sweep-only: nothing left to run" >&2; exit 2; }

before=$(git rev-parse --verify --quiet "$1^{commit}") || { echo "no commit $1" >&2; exit 2; }
after=$(git rev-parse --verify --quiet "$2^{commit}") || { echo "no commit $2" >&2; exit 2; }
[ "$before" != "$after" ] || { echo "$1 and $2 are the same commit" >&2; exit 2; }
primary=$(cd "$(git rev-parse --git-common-dir)/.." && pwd)
parent=${VR_PERFAB_PARENT:-$HOME/Projects}

# A worktree at the commit: a clean, detached one already there, else a new one by the hash's name.
worktree() {
    local commit=$1 path="" head="" detached=0 line found=""
    while IFS= read -r line; do
        case "$line" in
            "worktree "*) path=${line#worktree }; head=""; detached=0 ;;
            "HEAD "*) head=${line#HEAD } ;;
            detached) detached=1 ;;
            "")
                if [ -z "$found" ] && [ "$head" = "$commit" ] && [ $detached -eq 1 ] && [ "$path" != "$primary" ] && [ "$path" != "$ROOT" ] \
                    && [ -d "$path" ] && [ -z "$(git -C "$path" status --porcelain --untracked-files=no 2>/dev/null)" ]; then
                    found=$path
                fi ;;
        esac
    done < <(git worktree list --porcelain; echo)
    if [ -n "$found" ]; then echo "$found"; return 0; fi
    path="$parent/reclaimer-perfab-${commit:0:9}"
    if [ -e "$path" ]; then
        echo "$path is taken and not a clean worktree at ${commit:0:9}: move it, or set VR_PERFAB_PARENT" >&2
        return 1
    fi
    git worktree add --detach "$path" "$commit" >&2 || return 1
    echo "$path"
}
wt_before=$(worktree "$before") || exit 1
wt_after=$(worktree "$after") || exit 1
# A client left up by a sweep that was stopped (Ctrl-C, a kill) goes with the check.
[ $sweep -eq 0 ] && [ $stress -eq 0 ] || trap 'for w in "$wt_before" "$wt_after"; do (cd "$w" && tools/client-test/quick.sh stop >/dev/null 2>&1); done' EXIT

out="$ROOT/build/perf-ab/$(date +%Y-%m-%d_%H.%M.%S)"
mkdir -p "$out/before" "$out/after"
printf 'before %s %s\nafter %s %s\n' "${before:0:9}" "$wt_before" "${after:0:9}" "$wt_after" > "$out/refs.txt"
mapfile -t sides < <(python3 -I "$ROOT/tools/perf_ab.py" --order "$runs")
printf '%s\n' "${sides[@]}" > "$out/order.txt"
echo "before ${before:0:9} in $wt_before; after ${after:0:9} in $wt_after; $runs runs a side, in $out"

declare -A count=([before]=0 [after]=0)
sweep_args=""; [ -z "$scenes" ] || sweep_args="--scenes $scenes"
for side in "${sides[@]}"; do
    count[$side]=$((count[$side] + 1))
    n=${count[$side]}
    if [ "$side" = before ]; then wt=$wt_before; else wt=$wt_after; fi
    if [ $bench -eq 1 ]; then
        # bench.sh prints its report; the table reads the GameTest log's own BENCH lines, copied beside it.
        bash -c "cd '$wt' && tools/bench.sh; status=\$?; \
            cp build/gametest-main.log '$out/$side/bench-$n.log'; exit \$status" > "$out/$side/bench-$n.out" 2>&1
        echo "$side bench $n: exit $? $(date +%H:%M)"
    fi
    if [ $sweep -eq 1 ]; then
        log="$out/$side/sweep-$n.log"
        # The client's start, the sweep and its stop (quick.sh start goes ahead inside the hold: VR_HEAVY_HELD).
        bash -c "cd '$wt' && VR_GPU=${VR_GPU-1} tools/client-test/quick.sh start \
            && tools/client-test/perf-sweep.sh $sweep_args; status=\$?; tools/client-test/quick.sh stop >/dev/null 2>&1; \
            [ \$status -eq 0 ] && cp -rL build/perf-sweep/last '$out/$side/sweep-$n'; exit \$status" > "$log" 2>&1
        echo "$side sweep $n: exit $? $(date +%H:%M)"
    fi
    if [ $stress -eq 1 ]; then
        # The script is this checkout's, run on that worktree's client: an older commit need not have it.
        VR_GPU=${VR_GPU-1} "$ROOT/tools/client-test/display-stress.sh" ${cases:+--cases "$cases"} "$wt" "$out/$side/stress-$n" \
            > "$out/$side/stress-$n.log" 2>&1
        echo "$side stress $n: exit $? $(date +%H:%M)"
    fi
done
echo
if [ $history -eq 1 ]; then
    python3 -I "$ROOT/tools/perf_ab.py" --from-history "$before" "$after" "$out"
else
    python3 -I "$ROOT/tools/perf_ab.py" "$out"
fi

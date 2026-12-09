#!/usr/bin/env bash
# Runs a list of steps one after another in one heavy hold, stopping at the first that fails (the owner's "Build it" on
# n1209e-idea-heavy-batch, 2026-12-09: a lane's look, fault checks and landings each took a place in the heavy queue, 30 to 90 minutes a
# wait; lane C ran them as one job in about 25 minutes). Started by tools/heavy.sh, never on its own:
#
#   tools/heavy.sh --batch FILE
#
# FILE holds one step a line: a shell command, run with bash -c in the folder heavy.sh was started in (so a step that works in another
# worktree says `cd ~/Projects/reclaimer-wN && ...`). Blank lines and lines starting with "#" are skipped. The file is read once, at
# the start: an edit while the batch runs changes nothing. A step that names tools/heavy.sh is refused before anything runs, as it
# would wait for the hold it is in. Each step prints "heavy-batch: step I of N: COMMAND" on stderr first; a step that fails ends the
# batch with its exit status and a line naming the steps not run, so a branch's landing still stands on its own checks
# (tools/ship.sh refuses as it always does), and the next branch's ship never starts after a refusal.
#
# A step "go GOFILE [MINUTES]" holds the batch until GOFILE exists (the owner's "Build it" on n1209i-hud-ship-gate, 2026-12-09: a builder
# queued twice per PR, look and faults then the ship, and the second wait was about 50 minutes). So a look, its fault checks and the
# landing go in one hold, with the agent's eye between them: it reads the look and touches GOFILE to go on, or writes "stop" in it to
# end the batch there (status 1). GOFILE is read from heavy.sh's folder, polled every 2 s and removed once read, so the next batch's
# gate starts shut. The wait is MINUTES (default 10, at most 10, whole minutes) so an idle lock never holds the other lanes long: with
# no go by then the batch stops with status 4 and a line saying so, and the steps after it are queued again by hand. A step that starts
# with the word "go" is always this gate (a Go toolchain's command would be written "command go ...").
#
#   tools/heavy-batch.sh --check FILE
#
# reads FILE as a run would and says how many steps it has, or why it would be refused (status 2), running nothing. tools/heavy.sh
# --batch checks this way before it takes a ticket.
set -u

check_only=0
if [ "${1:-}" = --check ]; then check_only=1; shift; fi
[ $# -eq 1 ] || { echo "usage: tools/heavy.sh --batch FILE   (tools/heavy-batch.sh [--check] FILE)" >&2; exit 2; }
file=$1
[ -f "$file" ] && [ -r "$file" ] || { echo "heavy-batch: cannot read the steps in '$file'" >&2; exit 2; }

steps=()
while IFS= read -r line || [ -n "$line" ]; do
    line=${line%$'\r'}
    trimmed=${line#"${line%%[![:space:]]*}"}
    case "$trimmed" in '' | '#'*) continue ;; esac
    steps+=("$trimmed")
done < "$file"
[ "${#steps[@]}" -gt 0 ] || { echo "heavy-batch: '$file' has no steps" >&2; exit 2; }
for i in "${!steps[@]}"; do
    if [[ "${steps[$i]}" =~ ^go([[:space:]]|$) ]]; then
        read -r _ gofile minutes extra <<< "${steps[$i]}"
        if [ -z "${gofile:-}" ] || [ -n "${extra:-}" ] || ! [[ "${minutes:-10}" =~ ^[0-9]+$ ]] || [ "$((10#${minutes:-10}))" -lt 1 ] || [ "$((10#${minutes:-10}))" -gt 10 ]; then
            echo "heavy-batch: step $((i + 1)) is not 'go GOFILE [MINUTES]' with MINUTES from 1 to 10: ${steps[$i]}" >&2
            exit 2
        fi
        continue
    fi
    if [[ " ${steps[$i]} " =~ [[:space:]/]heavy\.sh[[:space:]] ]]; then
        echo "heavy-batch: step $((i + 1)) names tools/heavy.sh, which would wait for the hold it runs in: drop it, every step is already in the hold" >&2
        exit 2
    fi
done
n=${#steps[@]}
if [ "$check_only" = 1 ]; then
    echo "heavy-batch: $n step$([ "$n" = 1 ] || echo s) in $file"
    exit 0
fi

for i in "${!steps[@]}"; do
    echo "heavy-batch: step $((i + 1)) of $n: ${steps[$i]}" >&2
    status=0
    if [[ "${steps[$i]}" =~ ^go([[:space:]]|$) ]]; then
        read -r _ gofile minutes _ <<< "${steps[$i]}"
        minutes=$((10#${minutes:-10}))
        # VR_BATCH_GO_POLL and VR_BATCH_GO_SECONDS (the poll and the whole wait, in seconds) are for a test.
        poll=${VR_BATCH_GO_POLL:-2}
        echo "heavy-batch: waiting up to ${minutes}m for $gofile: touch it to go on, or write 'stop' in it to end the batch here" >&2
        deadline=$((SECONDS + ${VR_BATCH_GO_SECONDS:-$((minutes * 60))}))
        while [ ! -e "$gofile" ] && [ "$SECONDS" -lt "$deadline" ]; do sleep "$poll"; done
        if [ ! -e "$gofile" ]; then
            echo "heavy-batch: no go in ${minutes}m ($gofile): the batch stops here so the lock does not sit idle; queue steps $((i + 2)) to $n again" >&2
            exit 4
        fi
        word=""
        read -r word _ < "$gofile" 2>/dev/null || true
        rm -f "$gofile"
        if [ "$word" = stop ]; then
            echo "heavy-batch: told to stop at step $((i + 1)) of $n ($gofile)$([ $((i + 1)) -lt "$n" ] && echo "; steps $((i + 2)) to $n not run")" >&2
            exit 1
        fi
        echo "heavy-batch: go ($gofile)" >&2
        continue
    fi
    bash -c "${steps[$i]}" || status=$?
    if [ "$status" -ne 0 ]; then
        if [ $((i + 1)) -lt "$n" ]; then
            echo "heavy-batch: step $((i + 1)) of $n failed (exit $status); steps $((i + 2)) to $n not run" >&2
        else
            echo "heavy-batch: step $((i + 1)) of $n failed (exit $status)" >&2
        fi
        exit "$status"
    fi
done
echo "heavy-batch: all $n step$([ "$n" = 1 ] || echo s) passed" >&2

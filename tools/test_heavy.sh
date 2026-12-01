#!/usr/bin/env bash
# Tests tools/heavy.sh: that jobs are served in the order they asked, a job that died in the queue does not hold it, the command's status
# and environment come through, and no ticket is left behind (t1126a-heavy-queue-fifo, 2026-11-26). It uses a lock of its own
# (VR_HEAVY_LOCK), never the machine's.
set -u
cd "$(dirname "$0")/.."
heavy=$PWD/tools/heavy.sh
tmp=$(mktemp -d)
trap 'kill $(jobs -p) 2>/dev/null; rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
export VR_HEAVY_LOCK=$tmp/heavy.lock
export VR_HEAVY_DAEMON_LOGS=""  # never prune the machine's own daemon logs from a test; the prune has its own check below
unset VR_HEAVY_HELD VR_HEAVY_TICKET

# A job that holds the lock for a while, and is known to hold it before the others ask.
hold() { # seconds
    rm -f "$tmp/held"
    bash "$heavy" bash -c "touch '$tmp/held'; sleep $1" 2>/dev/null &
    for _ in $(seq 1 100); do [ -e "$tmp/held" ] && return; sleep 0.1; done
    echo "FAIL: the first job never took the lock"; fails=$((fails + 1))
}

# Six jobs that ask in order while one holds the lock run in that order. flock alone wakes any of them: run once, this is a chance.
hold 3
: > "$tmp/order"
for n in 1 2 3 4 5 6; do
    bash "$heavy" bash -c "echo $n >> '$tmp/order'" 2>/dev/null &
    sleep 0.3
done
wait
check "six jobs run in the order they asked" "1 2 3 4 5 6" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "no ticket is left behind" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"

# A job killed while it waits does not hold the queue: the one behind it still runs.
hold 3
: > "$tmp/order"
bash "$heavy" bash -c "echo killed >> '$tmp/order'" 2>/dev/null &
doomed=$!
sleep 0.4
bash "$heavy" bash -c "echo after >> '$tmp/order'" 2>/dev/null &
sleep 0.4
kill -9 "$doomed" 2>/dev/null
wait
check "a job killed in the queue is passed over" "after" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "a killed job's ticket is cleared" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"

# A job that asked earlier and is still alive is served first, whatever the lock would do: a stand-in for a job that took its ticket but
# is slow to reach the lock. The lock is free, and the job that asks now still waits; when the one ahead is gone, it runs.
mkdir -p "$tmp/heavy.lock.queue"
bash -c 'exec -a heavy-stand-in sleep 60' &
ahead=$!
: > "$tmp/heavy.lock.queue/1000000000000000001-$ahead"
: > "$tmp/order"
bash "$heavy" bash -c "echo ran >> '$tmp/order'" 2>/dev/null &
waiter=$!
sleep 2.5
check "a job waits for a live job that asked before it" "" "$(cat "$tmp/order")"
kill "$ahead" 2>/dev/null
wait "$waiter"
check "and runs once that job is gone" "ran" "$(cat "$tmp/order")"
check "the stand-in's ticket is cleared" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"

# A ticket whose process id now belongs to another program (a pid taken again) is not a job and does not hold the queue.
mkdir -p "$tmp/heavy.lock.queue"
sleep 60 &
other=$!
: > "$tmp/heavy.lock.queue/1000000000000000002-$other"
check "a ticket of a program that is not a job is passed over" "ran" "$(timeout 20 bash "$heavy" bash -c 'echo ran' 2>/dev/null)"
kill "$other" 2>/dev/null
check "and its ticket is cleared" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"

# The command's own status and environment come through.
bash "$heavy" bash -c 'exit 7' 2>/dev/null; check "the command's exit status" 7 $?
check "the command is told it holds the lock" "1" "$(bash "$heavy" bash -c 'echo ${VR_HEAVY_HELD:-}' 2>/dev/null)"
check "the ticket is not given on to the command" "" "$(bash "$heavy" bash -c 'echo ${VR_HEAVY_TICKET:-}' 2>/dev/null)"
bash "$heavy" 2>/dev/null; check "no command is refused" 2 $?

# A ticket far older than the limit, with no job behind it that is alive, is dropped; a live job older than the limit is dropped too.
mkdir -p "$tmp/heavy.lock.queue"
: > "$tmp/heavy.lock.queue/1000000000000000000-1"
touch -d '3 days ago' "$tmp/heavy.lock.queue/1000000000000000000-1"
check "a very old ticket does not hold the queue" "ran" "$(bash "$heavy" bash -c 'echo ran' 2>/dev/null)"
check "and is cleared" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"

# Each job prunes the Gradle daemon's logs older than 7 days, and only those (n1201a-k-debug-console).
mkdir -p "$tmp/daemon/9.2.1"
: > "$tmp/daemon/9.2.1/daemon-1.out.log"; touch -d '8 days ago' "$tmp/daemon/9.2.1/daemon-1.out.log"
: > "$tmp/daemon/9.2.1/daemon-2.out.log"; touch -d '2 days ago' "$tmp/daemon/9.2.1/daemon-2.out.log"
: > "$tmp/daemon/9.2.1/registry.bin"; touch -d '30 days ago' "$tmp/daemon/9.2.1/registry.bin"
VR_HEAVY_DAEMON_LOGS=$tmp/daemon bash "$heavy" true 2>/dev/null
check "a daemon log older than 7 days is pruned" "no" "$([ -e "$tmp/daemon/9.2.1/daemon-1.out.log" ] && echo yes || echo no)"
check "a newer daemon log stays" "yes" "$([ -e "$tmp/daemon/9.2.1/daemon-2.out.log" ] && echo yes || echo no)"
check "the daemon's registry stays, however old" "yes" "$([ -e "$tmp/daemon/9.2.1/registry.bin" ] && echo yes || echo no)"
check "a missing daemon folder does not fail the job" "ran" "$(VR_HEAVY_DAEMON_LOGS=$tmp/nothing-here bash "$heavy" bash -c 'echo ran' 2>/dev/null)"

[ "$fails" -eq 0 ] && echo "ok heavy.sh"
exit "$fails"

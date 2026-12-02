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

# --queue shows the queue without joining it (the owner, 2026-12-01): no ticket, no wait, no ticket dropped, the lock never taken.
# On an empty queue it says nothing waits, and makes neither a ticket nor the lock file.
mkdir -p "$tmp/fresh"
out=$(VR_HEAVY_LOCK=$tmp/fresh/heavy.lock bash "$heavy" --queue 2>&1); check "--queue on an empty queue exits 0" 0 $?
check "and says no job waits" 1 "$(grep -c '^queue: *no jobs waiting' <<< "$out")"
check "and makes no ticket and no lock file" "" "$(ls -A "$tmp/fresh")"
VR_HEAVY_LOCK=$tmp/fresh/heavy.lock bash "$heavy" --queue extra 2>/dev/null; check "--queue with more after it is refused" 2 $?
check "and makes nothing either" "" "$(ls -A "$tmp/fresh")"

# -h and --help print the usage and exit 0, and an unknown option is refused; none of them makes a ticket or the lock file, or runs
# anything (--help once joined the queue and ran "--help" as a job, 2026-12-01).
for opt in -h --help; do
    out=$(VR_HEAVY_LOCK=$tmp/fresh/heavy.lock bash "$heavy" $opt 2>/dev/null); check "$opt exits 0" 0 $?
    check "$opt prints the usage" 1 "$(grep -c '^usage: tools/heavy.sh COMMAND' <<< "$out")"
done
VR_HEAVY_LOCK=$tmp/fresh/heavy.lock bash "$heavy" --frobnicate 2>/dev/null; check "an unknown option is refused" 2 $?
VR_HEAVY_LOCK=$tmp/fresh/heavy.lock bash "$heavy" -x echo ran > "$tmp/dash-out" 2>/dev/null; check "and a dash before a command too" 2 $?
check "and runs nothing" "" "$(cat "$tmp/dash-out")"
check "and none of them makes a ticket or the lock file" "" "$(ls -A "$tmp/fresh")"

# With one job holding the lock and two waiting, it names the holder and lists the two in the order they asked, at once, while the
# lock is still held, and adds no ticket.
hold 5
holder=$!
: > "$tmp/order"
bash "$heavy" bash -c "echo waiter-one >> '$tmp/order'" 2>"$tmp/wait-one" &
one=$!
sleep 0.3
bash "$heavy" bash -c "echo waiter-two >> '$tmp/order'" 2>"$tmp/wait-two" &
sleep 0.5
before=$(ls "$tmp/heavy.lock.queue")
started=$(date +%s%N)
out=$(bash "$heavy" --queue 2>&1); status=$?
took=$((($(date +%s%N) - started) / 1000000))
check "--queue beside a held lock exits 0" 0 "$status"
check "and returns at once (under 3 s)" "yes" "$([ "$took" -lt 3000 ] && echo yes || echo "no, $took ms")"
check "while the lock is still held (no job behind it has run)" "" "$(cat "$tmp/order")"
check "it says the lock is held, and by which job" 1 "$(grep -cE "^lock: +HELD .* by pid $holder for [0-9]+s, in [^:]+: bash -c touch " <<< "$out")"
check "it lists the waiting jobs in the order they asked" "1 waiter-one 2 waiter-two" \
    "$(sed -nE 's/^ +([0-9]+)\. pid [0-9]+ waiting, .*(waiter-[a-z]+).*/\1 \2/p' <<< "$out" | tr '\n' ' ' | sed 's/ $//')"
check "and counts them" 1 "$(grep -c '^total: *2 jobs waiting$' <<< "$out")"
check "it adds no ticket" "$before" "$(ls "$tmp/heavy.lock.queue")"
wait
check "the jobs behind it then run in their order" "waiter-one waiter-two" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
# Each waiting job's own line names the job it waits on, as --queue does, not by a raw ticket (n1201d-wait-line-names-job): the first
# waits on the holder, the second on the first.
check "a job waiting on the holder names it" 1 \
    "$(grep -cE "^heavy.sh: waiting for another heavy job to finish: pid $holder, in [^:]+: bash -c touch " "$tmp/wait-one")"
check "a job behind a ticket names that job" 1 \
    "$(grep -cE "^heavy.sh: 2 in the queue, behind pid $one, in [^:]+: bash -c echo waiter-one " "$tmp/wait-two")"
check "and no line names a raw ticket" 0 "$(cat "$tmp/wait-one" "$tmp/wait-two" | grep -cE 'behind [0-9]+-[0-9]+')"

# The table's device is not trusted (review of 2026-12-01): on btrfs and overlayfs stat gives a device that is not the one /proc/locks
# prints, and a held lock read as free. A table of our own (VR_HEAVY_PROC_LOCKS) stands in for that kernel's: the holder's line on
# another device still names it, through the lock file its process has open; a line on the lock's inode whose process does not have
# the file open (the same inode on another file system) is taken neither for the holder nor for a waiter; and a line whose process
# cannot be read (gone) counts only when its device is stat's own, as before.
hold 4
holder=$!
inode=$(stat -L -c %i "$VR_HEAVY_LOCK")
key=$(printf '%02x:%02x:%s' $(stat -L -c '%Hd %Ld' "$VR_HEAVY_LOCK") "$inode")
sleep 60 &
stranger=$!
printf '%s\n' "1: FLOCK  ADVISORY  WRITE $stranger fe:ef:$inode 0 EOF" "2: FLOCK  ADVISORY  WRITE $holder fe:ef:$inode 0 EOF" \
    "2: -> FLOCK  ADVISORY  WRITE $stranger fe:ef:$inode 0 EOF" > "$tmp/locks"
out=$(VR_HEAVY_PROC_LOCKS=$tmp/locks bash "$heavy" --queue 2>&1)
check "a holder the table puts on another device is still found" 1 "$(grep -cE "^lock: +HELD .* by pid $holder for [0-9]+s, in [^:]+: bash -c touch " <<< "$out")"
check "a process on the lock's inode without the file open is neither holder nor waiter" 0 "$(grep -cE "pid $stranger([^0-9]|$)" <<< "$out")"
echo "1: FLOCK  ADVISORY  WRITE 999999999 $key 0 EOF" > "$tmp/locks"
out=$(VR_HEAVY_PROC_LOCKS=$tmp/locks bash "$heavy" --queue 2>&1)
check "a holder that cannot be read is found by the device and inode" 1 "$(grep -c '^lock: *HELD .* by pid 999999999, a process this shell cannot see' <<< "$out")"
echo "1: FLOCK  ADVISORY  WRITE 999999999 fe:ef:$inode 0 EOF" > "$tmp/locks"
out=$(VR_HEAVY_PROC_LOCKS=$tmp/locks bash "$heavy" --queue 2>&1)
check "but not by the inode alone" 1 "$(grep -c '^lock: *free ' <<< "$out")"
# A job waiting on a holder this shell cannot see names its process id and nothing more; with no table to read it names no one, as
# before. Both wait for the real holder and run after it.
echo "1: FLOCK  ADVISORY  WRITE 999999999 $key 0 EOF" > "$tmp/locks-gone"
VR_HEAVY_PROC_LOCKS=$tmp/locks-gone bash "$heavy" true 2>"$tmp/wait-gone" &
VR_HEAVY_PROC_LOCKS=$tmp/no-such-table bash "$heavy" true 2>"$tmp/wait-blind" &
# Another user's process (pid 1, root's, when this shell is not root): its command can be read, its folder cannot.
other_user=0
if [ "$(id -u)" != 0 ] && [ -r /proc/1/cmdline ] && ! readlink /proc/1/cwd >/dev/null 2>&1; then
    other_user=1
    echo "1: FLOCK  ADVISORY  WRITE 1 $key 0 EOF" > "$tmp/locks-other"
    VR_HEAVY_PROC_LOCKS=$tmp/locks-other bash "$heavy" true 2>"$tmp/wait-other" &
fi
kill "$stranger" 2>/dev/null
wait
check "a holder it cannot see is named by its process id alone" 1 \
    "$(grep -cx 'heavy.sh: waiting for another heavy job to finish: pid 999999999' "$tmp/wait-gone")"
if [ "$other_user" = 1 ]; then
    check "another user's holder is named by its process id alone" 1 \
        "$(grep -cx 'heavy.sh: waiting for another heavy job to finish: pid 1' "$tmp/wait-other")"
else
    echo "skip: another user's holder (this shell can read pid 1's folder)"
fi
check "with no table to read, the line names no one" 1 "$(grep -cx 'heavy.sh: waiting for another heavy job to finish' "$tmp/wait-blind")"

# A dead ticket (a process id no process can have) is listed as dead and left where it is: dropping it is a waiting job's work.
mkdir -p "$tmp/heavy.lock.queue"
dead=$tmp/heavy.lock.queue/1000000000000000004-999999999
: > "$dead"
out=$(bash "$heavy" --queue 2>&1)
check "a dead ticket is listed as dead" 1 "$(grep -c '^ *1\. DEAD .*no process 999999999' <<< "$out")"
check "and is not counted as waiting" 1 "$(grep -c '^total: *no jobs waiting; 1 dead' <<< "$out")"
check "and is still there afterwards" "yes" "$([ -e "$dead" ] && echo yes || echo no)"
rm -f "$dead"

[ "$fails" -eq 0 ] && echo "ok heavy.sh"
exit "$fails"

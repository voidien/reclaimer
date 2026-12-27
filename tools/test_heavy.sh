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
unset VR_HEAVY_HELD VR_HEAVY_TICKET VR_HEAVY_JOBLOG VR_HEAVY_JOBLOG_LINES  # the job log beside this lock, never the machine's
# One slot, as the machine has until its file says two (heavy-two-slots): a folder of the test's own for the machine's files, and no
# override from the caller. The two-slot checks at the end set theirs.
export VR_HEAVY_CONF_DIR=$tmp/conf
unset VR_HEAVY_SLOTS VR_HEAVY_MEM_GB VR_HEAVY_MEMINFO VR_HEAVY_WHOLE SHIP_LOOKS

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
# lock is still held, and adds no ticket. (Seven seconds: the guesses below need it held for a second and more.)
hold 7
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
# From the job log it guesses when the holder ends and each waiting job starts (n1201g-heavy-job-log): the median run of the last
# jobs of the same kind, not counting a killed one, and a line that is not a job's passed over. Made-up past runs: "touch" (the
# holder's kind) ran 100, 100 and 400 s, and once 1,000 s before it was killed; "echo" (both waiters') ran 60 s twice.
now=$(date +%s)
printf '%s\n' "$((now - 9000))	$((now - 9000))	$((now - 8900))	0	/x	bash -c touch /a; sleep 9" \
    "$((now - 8000))	$((now - 8000))	$((now - 7900))	3	/x	bash -c touch /b" \
    "$((now - 7000))	$((now - 7000))	$((now - 6600))	0	/x	bash -c touch /c" \
    "$((now - 6000))	$((now - 6000))	$((now - 5000))	killed	/x	bash -c touch /d" \
    "not a job's line" > "$tmp/past.log"
printf '%s\n' "$((now - 5000))	$((now - 5000))	$((now - 4940))	0	/x	bash -c echo one" \
    "$((now - 4000))	$((now - 4000))	$((now - 3940))	0	/y	bash -c echo two" > "$tmp/past-echo.log"
cat "$tmp/past-echo.log" >> "$tmp/past.log"
sleep 1.2
out=$(VR_HEAVY_JOBLOG=$tmp/past.log bash "$heavy" --queue 2>&1)
# The holder has held the lock for the seconds its line says (a second at least, so the time held is seen taken off), so it ends
# 100 s less those from now.
held=$(sed -nE 's/^lock: .* for ([0-9]+)s, in .*/\1/p' <<< "$out")
held=${held:-0}
check "the holder has held the lock a second or more" yes "$([ "$held" -ge 1 ] && [ "$held" -le 6 ] && echo yes || echo "no, $held")"
check "it guesses when the holder ends, from its kind's median less the time it has held the lock" 1 \
    "$(grep -cE "^        guess: ends about [0-9]{2}:[0-9]{2} \(in 1m$(printf %02d $((40 - held)))s\), runs about 1m40s \(guess from 3 runs of 'touch'\)$" <<< "$out")"
check "and when the first waiting job starts, and how long it runs" 1 \
    "$(grep -cE "^      guess: starts about [0-9]{2}:[0-9]{2} \(in 1m$(printf %02d $((40 - held)))s\), runs about 1m00s \(guess from 2 runs of 'echo'\)$" <<< "$out")"
check "and the second one a run after it" 1 \
    "$(grep -cE "^      guess: starts about [0-9]{2}:[0-9]{2} \(in 2m$(printf %02d $((40 - held)))s\), runs about 1m00s" <<< "$out")"
check "each guess line comes under its job's line" "lock guess 1 guess 2 guess" \
    "$(grep -oE '^(lock|        guess|      guess|  [0-9]\.)' <<< "$out" | tr -d ' .' | paste -sd' ')"
# A hold past VR_HEAVY_LONG_HOLD seconds (15 minutes) says a small check can go through tools/light.sh (n1213c-idea-heavy-long-hold).
check "a hold under 15 minutes says nothing of its length" 0 "$(grep -c 'long hold' <<< "$out")"
out=$(VR_HEAVY_LONG_HOLD=1 VR_HEAVY_JOBLOG=$tmp/past.log bash "$heavy" --queue 2>&1)
check "a hold past the limit names the light lane, under the holder's lines" 1 \
    "$(grep -A1 '^        guess: ends' <<< "$out" | grep -cE '^        long hold: past 1s; .*tools/light\.sh ')"
# With no past runs of the holder's kind, it says so, and a start behind it is only the earliest it can be.
out=$(VR_HEAVY_JOBLOG=$tmp/past-echo.log bash "$heavy" --queue 2>&1)
check "a holder with no past runs is said to have none" 1 "$(grep -cx "        guess: no past runs of 'touch', so no guess when it ends" <<< "$out")"
check "and a job behind it starts no sooner than now" 1 \
    "$(grep -cx "      guess: starts no sooner than now, a job ahead having no past runs, runs about 1m00s (guess from 2 runs of 'echo')" <<< "$out")"
check "and the next no sooner than a run after it" 1 \
    "$(grep -cE "^      guess: starts no sooner than [0-9]{2}:[0-9]{2} \(in 1m00s\), a job ahead having no past runs, runs about 1m00s" <<< "$out")"
check "with no job log at all, no past runs" 3 "$(VR_HEAVY_JOBLOG=$tmp/no-such.log bash "$heavy" --queue 2>&1 | grep -c 'no past runs')"
check "and the guesses took no ticket and let no job run" "$before" "$(ls "$tmp/heavy.lock.queue")"
check "while the lock was still held" "" "$(cat "$tmp/order")"
wait
check "the jobs behind it then run in their order" "waiter-one waiter-two" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
# Each waiting job's own line names the job it waits on, as --queue does, not by a raw ticket (n1201d-wait-line-names-job): the first
# waits on the holder, the second on the first.
check "a job waiting on the holder names it" 1 \
    "$(grep -cE "^heavy.sh: waiting for another heavy job to finish: pid $holder, in [^:]+: bash -c touch " "$tmp/wait-one")"
check "a job behind a ticket names that job" 1 \
    "$(grep -cE "^heavy.sh: 2 in the queue, behind pid $one, in [^:]+: bash -c echo waiter-one " "$tmp/wait-two")"
check "and no line names a raw ticket" 0 "$(cat "$tmp/wait-one" "$tmp/wait-two" | grep -cE 'behind [0-9]+-[0-9]+')"

# A path in a session's folder under /tmp is shortened to its file name before the 80-character cut (n1201g-job-short-scratch-path).
rm -f "$tmp/held"
bash "$heavy" bash -c "touch '$tmp/held'; sleep 3" /tmp/claude-1000/s/0123456789abcdef/scratchpad/the-job.sh 2>/dev/null &
held_job=$!
for _ in $(seq 1 100); do [ -e "$tmp/held" ] && break; sleep 0.1; done
out=$(bash "$heavy" --queue 2>&1)
check "a scratchpad path shows as its file name" 1 "$(grep -cE '^lock: +HELD .*sleep 3 \.\.\./the-job\.sh$' <<< "$out")"
check "and the session's folder is not shown" 0 "$(grep -c '/tmp/claude-' <<< "$out")"
wait "$held_job"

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

# The job log (n1201g-heavy-job-log). Beside the lock by default: the jobs above wrote to this test's own, not the machine's.
check "the job log is beside the lock" yes "$([ -s "$tmp/heavy-jobs.log" ] && echo yes || echo no)"
# Each job that got the lock leaves one line: when it asked, got the lock and ended, its status, its folder and its command.
log=$tmp/jobs.log
VR_HEAVY_JOBLOG=$log bash "$heavy" bash -c 'exit 7' 2>/dev/null; check "a job that is logged keeps its own exit status" 7 $?
VR_HEAVY_JOBLOG=$log bash "$heavy" bash -c $'echo "a\ttab\nand a line"; sleep 1' >/dev/null 2>&1
check "each job logs one line" 2 "$(wc -l < "$log")"
IFS=$'\t' read -r asked got ended status folder command < "$log"
check "a failed job logs its status" 7 "$status"
check "and its folder" "$PWD" "$folder"
check "and its command" "bash -c exit 7" "$command"
check "asked, got the lock and ended, in that order" yes "$([ "$asked" -le "$got" ] && [ "$got" -le "$ended" ] && echo yes || echo no)"
check "a tab or a newline in the command is made a space, so the line keeps six fields" 1 \
    "$(awk -F'\t' 'NR == 2 && NF == 6 && $4 == "0" && $6 ~ /a tab and a line/ && $3 - $2 >= 1' "$log" | wc -l)"
# A job that waited logs the wait: it asked before the job ahead of it let the lock go.
log=$tmp/jobs-wait.log
VR_HEAVY_JOBLOG=$log hold 2
VR_HEAVY_JOBLOG=$log bash "$heavy" true 2>/dev/null
wait
check "a job that waited logs when it asked and when it got the lock" yes "$(awk -F'\t' 'NR == 2 && $2 - $1 >= 1 { print "yes" }' "$log")"
# A wait for the Android build counts as waited, not as run time: "got the lock" is taken once the job can start. A stub pgrep sees the
# Android build once, and a stub sleep makes its 15 s poll 2 s, for this one job only; any other call goes to the real ones.
log=$tmp/jobs-android.log
mkdir -p "$tmp/stub"
real_pgrep=$(command -v pgrep) real_sleep=$(command -v sleep)
printf '#!/usr/bin/env bash\ncase "$*" in *nvil/gradle/wrapper*) [ -e "%s" ] && rm -f "%s" && exit 0; exit 1 ;; esac\nexec %s "$@"\n' \
    "$tmp/android" "$tmp/android" "$real_pgrep" > "$tmp/stub/pgrep"
printf '#!/usr/bin/env bash\n[ "$*" = 15 ] && exec %s 2\nexec %s "$@"\n' "$real_sleep" "$real_sleep" > "$tmp/stub/sleep"
chmod +x "$tmp/stub/pgrep" "$tmp/stub/sleep"
touch "$tmp/android"
PATH=$tmp/stub:$PATH VR_HEAVY_JOBLOG=$log bash "$heavy" true 2>/dev/null
check "the stub Android build was seen and waited for" no "$([ -e "$tmp/android" ] && echo yes || echo no)"
check "a wait for the Android build is logged as waited, not run" yes \
    "$(awk -F'\t' 'NR == 1 && $2 - $1 >= 2 && $3 - $2 <= 1 { print "yes" }' "$log")"
# A job killed while it runs still logs, as killed: the TERM reaches the shell under the lock and the command.
log=$tmp/jobs-killed.log
rm -f "$tmp/held"
VR_HEAVY_JOBLOG=$log bash "$heavy" bash -c "touch '$tmp/held'; exec sleep 30" 2>/dev/null &
killed=$!
for _ in $(seq 1 100); do [ -e "$tmp/held" ] && break; sleep 0.1; done
shell=$(pgrep -o -P "$killed")
kill -TERM "$shell"; pkill -TERM -P "$shell"
wait "$killed"
check "a killed job ends as one would" 143 $?
check "and still logs a line, as killed" killed "$(cut -f4 "$log" 2>/dev/null)"
# The log keeps its last lines only (VR_HEAVY_JOBLOG_LINES, 2,000 on the machine).
log=$tmp/jobs-cut.log
for n in 1 2 3 4 5; do VR_HEAVY_JOBLOG=$log VR_HEAVY_JOBLOG_LINES=3 bash "$heavy" echo "$n" >/dev/null 2>&1; done
check "the log is cut to its last lines" "echo 3 echo 4 echo 5" "$(cut -f6 "$log" | tr '\n' ' ' | sed 's/ $//')"
check "and leaves no part file" "" "$(ls "$tmp" | grep -F 'jobs-cut.log.')"
# An empty VR_HEAVY_JOBLOG writes no log at all.
mkdir -p "$tmp/nolog"
VR_HEAVY_LOCK=$tmp/nolog/heavy.lock VR_HEAVY_JOBLOG= bash "$heavy" true 2>/dev/null
check "an empty VR_HEAVY_JOBLOG logs nothing" "" "$(ls "$tmp/nolog" | grep -v '^heavy.lock')"

# --log sums the log: the jobs, minutes run and waited, the longest waits first, the kinds that ran longest; --since keeps the jobs
# that asked on or after a day. A job's kind is its command without wrappers, paths, filters and options.
log=$tmp/jobs-sum.log
printf '%s\n' "1000000000	1000000060	1000000660	0	$HOME/a	VR_X=1 timeout 900 ./gradlew build --tests *FooTest* -Pa=b" \
    "1000000100	1000000660	1000000720	1	/b	tools/ship.sh" \
    "1000000700	1000000720	1000000750	killed	/c	python3 -I tools/fault.py main X F a b" \
    "1000000750	1000000750	1000000762	0	/d	bash tools/gametest.sh main SomeFilter" \
    "half a line	1000000000" > "$log"
out=$(VR_HEAVY_JOBLOG=$log bash "$heavy" --log 2>&1); check "--log exits 0" 0 $?
check "it counts the jobs, passed, failed and killed" 1 "$(grep -cE '^jobs: +4 from .*: 2 passed, 1 failed, 1 killed$' <<< "$out")"
check "it sums the minutes run" 1 "$(grep -cx 'run:     11.7 minutes' <<< "$out")"
check "and the minutes waited" 1 "$(grep -cx 'waited:  10.7 minutes, 2m40s a job on average' <<< "$out")"
check "the longest waits come first, and a job that waited for nothing is not one" "9m20s 1m00s 20s" \
    "$(sed -n '/^longest waits:/,/^kinds/p' <<< "$out" | grep -oE '^ +[0-9][0-9ms]+' | tr -d ' ' | tr '\n' ' ' | sed 's/ $//')"
check "a wait names its job, its folder from home as ~" 1 "$(grep -cE '^ +1m00s +asked .*, in ~/a: VR_X=1 timeout 900 ./gradlew build' <<< "$out")"
check "the kinds, most time run first" "gradlew build|ship.sh|fault.py|gametest.sh main" \
    "$(sed -n '/^kinds/,$p' <<< "$out" | sed -n 's/^  \(.*[^ ]\) \+[0-9.]\+ minutes in .*/\1/p' | paste -sd'|')"
log2=$tmp/jobs-pipe.log
printf '%s\n' "1000000000	1000000000	1000000600	0	/e	bash -c ./gradlew compileJava fastTest --tests *X* -q 2>&1 | tail -20" \
    "1000000000	1000000000	1000000300	0	/f	./gradlew build && ./gradlew runData" \
    "1000000000	1000000000	1000000100	0	/g	./gradlew runData; echo done" \
    "1000000000	1000000000	1000000050	0	/h	./gradlew javadoc |tee out" > "$log2"
check "a Gradle run's tasks end at a pipe, && or ;" "gradlew compileJava fastTest|gradlew build|gradlew runData|gradlew javadoc" \
    "$(VR_HEAVY_JOBLOG=$log2 bash "$heavy" --log | sed -n '/^kinds/,$p' | sed -n 's/^  \(.*[^ ]\) \+[0-9.]\+ minutes in .*/\1/p' | paste -sd'|')"
check "--since a later day keeps none" 1 "$(VR_HEAVY_JOBLOG=$log bash "$heavy" --log --since 2001-09-11 | grep -c '^jobs: *none since')"
check "--since an earlier day keeps all" 1 "$(VR_HEAVY_JOBLOG=$log bash "$heavy" --log --since 2001-09-07 | grep -c '^jobs: *4 from')"
VR_HEAVY_JOBLOG=$log bash "$heavy" --log --since yesterday 2>/dev/null; check "--since that is not a date is refused" 2 $?
VR_HEAVY_JOBLOG=$log bash "$heavy" --log extra 2>/dev/null; check "--log with something else after it is refused" 2 $?
check "--log with no log says so" 1 "$(VR_HEAVY_JOBLOG=$tmp/no-such.log bash "$heavy" --log | grep -c '^jobs: *none yet')"
VR_HEAVY_LOCK=$tmp/fresh/heavy.lock VR_HEAVY_JOBLOG=$log bash "$heavy" --log >/dev/null 2>&1
check "and --log makes no ticket or lock file" "" "$(ls -A "$tmp/fresh")"

# --wait TARGET [SECONDS] (heavy-wait-warm, 2026-12-03): waits at most SECONDS for a job, by its log file or process id, and says one
# line: queued, running or done. It joins no queue, makes no ticket, takes no lock and drops nothing.
hold 4
rm -f "$tmp/wq.log"
bash "$heavy" bash -c 'echo first; echo boom; exit 7' > "$tmp/wq.log" 2>&1 &
queued=$!
sleep 0.5
tickets_before=$(ls "$tmp/heavy.lock.queue" | tr '\n' ' ')
start=$SECONDS
out=$(bash "$heavy" --wait "$tmp/wq.log" 1); check "--wait on a queued job exits 0" 0 $?
check "it says queued, with its place, and what is ahead (the job at the lock)" 1 \
    "$(grep -cE '^queued, position 1 of 1 \(ahead: the lock is held by pid [0-9]+, in .*: bash -c touch ' <<< "$out")"
check "and when it starts, as --queue guesses it" 1 \
    "$(grep -cE '\); starts (about|no sooner than) ' <<< "$out")"
check "it waited about the time it was given, not longer" yes "$([ $((SECONDS - start)) -le 2 ] && echo yes || echo no)"
# The start guess is a clock reading ("in 2s", then "now"), so the two calls are compared without it.
check "by process id it says the same" "$(sed 's/; starts .*//' <<< "$out")" \
    "$(bash "$heavy" --wait "$queued" 1 | sed 's/; starts .*//')"
check "and joined no queue: the tickets are the same" "$tickets_before" "$(ls "$tmp/heavy.lock.queue" | tr '\n' ' ')"
check "and the lock is still the other job's" 1 "$(bash "$heavy" --queue | grep -c '^lock: *HELD')"
wait "$queued"; wait
out=$(bash "$heavy" --wait "$tmp/wq.log" 5)
check "--wait on a job that has ended says its exit status" "done: exit 7" "$(head -n 1 <<< "$out")"
check "and shows the log's last lines" "first boom" "$(sed -n 's/^    //p' <<< "$out" | grep -v '^heavy.sh:' | tr '\n' ' ' | sed 's/ $//')"
check "by process id too" "done: exit 7" "$(bash "$heavy" --wait "$queued" 1 | head -n 1)"
check "a job that passed is exit 0" "done: exit 0" "$(bash "$heavy" true > "$tmp/ok.log" 2>&1; bash "$heavy" --wait "$tmp/ok.log" 1 | head -n 1)"

# A running job says for how long; --wait returns as soon as the job is done, within the time it has, and never past it.
rm -f "$tmp/held" "$tmp/wr.log"
bash "$heavy" bash -c "touch '$tmp/held'; sleep 3; echo finished" > "$tmp/wr.log" 2>&1 &
running=$!
for _ in $(seq 1 100); do [ -e "$tmp/held" ] && break; sleep 0.1; done
start=$SECONDS
check "a running job says for how long it has run and what it is" 1 \
    "$(bash "$heavy" --wait "$running" 1 | grep -cE '^running for [0-9]+s, in .*: bash -c touch ')"
out=$(bash "$heavy" --wait "$tmp/wr.log" 20)
check "it returns when the job ends, before the time is up" "done: exit 0" "$(head -n 1 <<< "$out")"
check "after about the time the job had left" yes "$([ $((SECONDS - start)) -ge 2 ] && [ $((SECONDS - start)) -le 8 ] && echo yes || echo no)"
check "and its last line is in the answer" 1 "$(grep -c '^    finished$' <<< "$out")"
wait "$running"

# The time is bounded: more than 270 s, or no number, is refused with status 2 and nothing else happens.
bash "$heavy" --wait "$tmp/wr.log" 271 2>/dev/null; check "--wait refuses more than 270 seconds" 2 $?
bash "$heavy" --wait "$tmp/wr.log" soon 2>/dev/null; check "--wait refuses a time that is no number" 2 $?
bash "$heavy" --wait 2>/dev/null; check "--wait with no target is refused" 2 $?
bash "$heavy" --wait "$tmp/wr.log" 1 2 2>/dev/null; check "--wait with a third word is refused" 2 $?
bash "$heavy" --wait "$tmp/no-such.log" 1 2>/dev/null; check "--wait on a file that is not there is refused" 2 $?
bash "$heavy" --wait "$tmp/wr.log" 270 > /dev/null; check "270 seconds is allowed (a finished job answers at once)" 0 $?
# A number past bash's integers once skipped the refusal and left the wait unbounded, and 08 crashed as bad octal (review of 2026-12-03).
bash "$heavy" --wait "$tmp/wr.log" 99999999999999999999 2>/dev/null; check "--wait refuses a 20-digit time" 2 $?
bash "$heavy" --wait "$tmp/wr.log" 0271 2>/dev/null; check "--wait refuses 0271 (more than 270 with a leading 0)" 2 $?
out=$(bash "$heavy" --wait "$tmp/wr.log" 08 2>&1); check "--wait reads 08 as eight seconds, not as bad octal" "0 done: exit 0" "$? $(head -n 1 <<< "$out")"

# A log no heavy job wrote to, and a process id no job has, are none (status 3). A job killed while it queued ends with no record:
# --wait that saw it queue says its status is unknown.
: > "$tmp/plain.log"
out=$(bash "$heavy" --wait "$tmp/plain.log" 1); check "a file no heavy job wrote to is none, status 3" "3 1" "$? $(grep -c '^none: ' <<< "$out")"
bash "$heavy" --wait 999999999 1 >/dev/null; check "a process id no job has is none, status 3" 3 $?
hold 4
rm -f "$tmp/wk.log"
bash "$heavy" bash -c 'true' > "$tmp/wk.log" 2>&1 &
doomed=$!
sleep 0.4
( sleep 1.5; kill -TERM "$doomed" ) &
out=$(bash "$heavy" --wait "$tmp/wk.log" 10)
check "a job killed while it queued ends --wait, as unknown" 1 "$(grep -c '^done: exit unknown' <<< "$out")"
wait
# It reads, it does not make: with no lock or queue yet, --wait leaves nothing behind.
VR_HEAVY_LOCK=$tmp/fresh2/heavy.lock bash "$heavy" --wait "$tmp/plain.log" 1 >/dev/null
check "and --wait makes no ticket, lock file or record" "" "$(ls -A "$tmp/fresh2" 2>/dev/null)"
# The record of a job is kept for two days at most; an empty VR_HEAVY_JOBLOG writes none.
mkdir -p "$tmp/norec"
VR_HEAVY_LOCK=$tmp/norec/heavy.lock VR_HEAVY_JOBLOG="" bash "$heavy" true 2>/dev/null
check "an empty VR_HEAVY_JOBLOG writes no record" no "$([ -e "$tmp/norec/heavy.lock.done" ] && echo yes || echo no)"
touch -d '3 days ago' "$tmp/heavy.lock.done/1"
bash "$heavy" true 2>/dev/null
check "a record older than two days goes with the next job's" "no" "$([ -e "$tmp/heavy.lock.done/1" ] && echo yes || echo no)"
check "records are one file for each job, in the lock's own folder" "yes" "$([ -n "$(ls "$tmp/heavy.lock.done")" ] && echo yes || echo no)"

# A script that runs heavy.sh twice, with light work between, is not done between its heavy steps, though the first left a record:
# it is "running, not at the heavy lock" while any process still writes to the log (review of 2026-12-03). A log whose name has
# glob characters is found as itself.
rm -f "$tmp/between" "$tmp/wt["*
cat > "$tmp/twice.sh" <<SCRIPT
bash "$heavy" bash -c 'echo one'
touch "$tmp/between"; sleep 3
bash "$heavy" bash -c 'echo two; exit 5'
SCRIPT
bash "$tmp/twice.sh" > "$tmp/wt[1].log" 2>&1 &
twice=$!
for _ in $(seq 1 100); do [ -e "$tmp/between" ] && break; sleep 0.1; done
out=$(bash "$heavy" --wait "$tmp/wt[1].log" 1)
check "a script between its heavy steps is running, not done" 1 "$(grep -cE "^running, not at the heavy lock: pid $twice, in " <<< "$out")"
check "and by its process id too" 1 "$(bash "$heavy" --wait "$twice" 1 | grep -cE "^running, not at the heavy lock: pid $twice, in ")"
out=$(bash "$heavy" --wait "$tmp/wt[1].log" 20)
check "once the script ends, --wait says the last step's status" "done: exit 5" "$(head -n 1 <<< "$out")"
wait "$twice"

# Two slots (heavy-two-slots, 2026-12-09). Waits until FILE exists, at most 10 s.
appears() { for _ in $(seq 1 100); do [ -e "$1" ] && return 0; sleep 0.1; done; return 1; }
rm -f "$tmp"/s-*
# One slot (the default, no machine file): a second job waits for the first, and --queue shows no slot 2.
bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 2; touch '$tmp/s-a-done'" 2>/dev/null &
appears "$tmp/s-a"
check "one slot: --queue shows no slot 2" 0 "$(bash "$heavy" --queue | grep -c '^slot 2:')"
check "one slot: a second job waits for the first" "after" \
    "$(bash "$heavy" bash -c "[ -e '$tmp/s-a-done' ] && echo after || echo beside" 2>/dev/null)"
wait
# The machine's file says two: --queue shows slot 2 free.
mkdir -p "$tmp/conf" && echo 2 > "$tmp/conf/heavy-slots"
check "a machine file of 2 gives two slots" 1 "$(bash "$heavy" --queue | grep -c '^slot 2: free ')"
rm -f "$tmp/conf/heavy-slots"
export VR_HEAVY_SLOTS=2
# Two slots with room: the second job runs beside the first, in slot 2, and --queue and --wait name it there.
rm -f "$tmp"/s-*
VR_HEAVY_MEM_GB=0 bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 4; touch '$tmp/s-a-done'" 2>/dev/null &
appears "$tmp/s-a"
VR_HEAVY_MEM_GB=0 bash "$heavy" bash -c "touch '$tmp/s-b'; sleep 2; [ -e '$tmp/s-a-done' ] && echo after || echo beside" > "$tmp/s-b.log" 2>/dev/null &
second=$!
appears "$tmp/s-b"
check "two slots: --queue names slot 2's holder" 1 "$(bash "$heavy" --queue | grep -cE '^slot 2: HELD .* by pid [0-9]+ for [0-9]+s, in .*: bash -c touch .*s-b')"
check "and --wait finds a job in slot 2" 1 "$(bash "$heavy" --wait "$second" 1 | grep -cE '^running for [0-9]+s, in .*\[slot 2\]$')"
wait
check "two slots: two short jobs run at once" "beside" "$(cat "$tmp/s-b.log")"
check "and --wait reads the slot-2 job's record once it is done" 1 "$(bash "$heavy" --wait "$second" 1 | grep -c '^done: exit 0')"
# The memory gate: under the budget the second job is held back while slot 2 is free, the hold is logged once, and the gate is read
# again while it waits: once there is room, the job goes, still beside the first.
rm -f "$tmp"/s-*
printf 'MemTotal: 32000000 kB\nMemAvailable:     1048576 kB\n' > "$tmp/meminfo"
export VR_HEAVY_MEMINFO=$tmp/meminfo VR_HEAVY_MEM_GB=2
bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 8; touch '$tmp/s-a-done'" 2>/dev/null &
appears "$tmp/s-a"
holds_before=$(grep -c '^memory-hold' "$tmp/heavy-jobs.log" 2>/dev/null)
bash "$heavy" bash -c "touch '$tmp/s-b'; [ -e '$tmp/s-a-done' ] && echo after || echo beside" > "$tmp/s-b.log" 2> "$tmp/s-b.err" &
sleep 4.5
check "the memory gate holds a second job while slot 2 is free" "no" "$([ -e "$tmp/s-b" ] && echo yes || echo no)"
check "the hold is one line in the job log" "$((holds_before + 1))" "$(grep -c '^memory-hold' "$tmp/heavy-jobs.log")"
check "and the line has the MB available and the budget" 1 "$(grep -cP '^memory-hold\t\d+\t1024\t2048\t' "$tmp/heavy-jobs.log")"
check "and the waiting job says why" 1 "$(grep -c 'held back: MemAvailable 1.0 GB is under the budget of 2 GB' "$tmp/s-b.err")"
check "--log counts the holds" 1 "$(bash "$heavy" --log | grep -c '^memory holds: [0-9]')"
printf 'MemTotal: 32000000 kB\nMemAvailable:     3145728 kB\n' > "$tmp/meminfo"
appears "$tmp/s-b"
wait
check "once there is room, the held job goes beside the first" "beside" "$(cat "$tmp/s-b.log")"
unset VR_HEAVY_MEMINFO
export VR_HEAVY_MEM_GB=0
# A whole-machine job (here a restart test, found by its name) waits for both slots, keeps its place, and takes both: a job that
# asked after it does not pass it, though slot 2 is free, and does not run beside it.
rm -f "$tmp"/s-* && mkdir -p "$tmp/bin" && : > "$tmp/order"
printf '#!/usr/bin/env bash\ntouch "%s/s-w"; echo whole >> "%s/order"; sleep 3; echo whole-end >> "%s/order"\n' "$tmp" "$tmp" "$tmp" > "$tmp/bin/restart-test.sh"
chmod +x "$tmp/bin/restart-test.sh"
bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 3; echo first >> '$tmp/order'" 2>/dev/null &
appears "$tmp/s-a"
bash "$heavy" "$tmp/bin/restart-test.sh" > "$tmp/s-w.log" 2>&1 &
whole=$!
sleep 0.5
bash "$heavy" bash -c "echo behind >> '$tmp/order'" 2>/dev/null &
sleep 1.5
check "a whole-machine job waits while one slot is held" "no" "$([ -e "$tmp/s-w" ] && echo yes || echo no)"
check "and the job behind it does not pass it" "" "$(cat "$tmp/order")"
appears "$tmp/s-w"
check "a whole-machine job holds both slots" 1 "$(bash "$heavy" --queue | grep -c '^slot 2: HELD .* by the same job, pid ')"
wait
check "it runs alone, after the first, and the job behind it after it" "first whole whole-end behind" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "--wait reads a whole-machine job's record by its pid" 1 "$(bash "$heavy" --wait "$whole" 1 | grep -c '^done: exit 0')"
# FIFO with two slots: with both held, four jobs run in the order they asked.
rm -f "$tmp"/s-* && : > "$tmp/order"
bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 3" 2>/dev/null &
appears "$tmp/s-a"
bash "$heavy" bash -c "touch '$tmp/s-b'; sleep 3" 2>/dev/null &
appears "$tmp/s-b"
for n in 1 2 3 4; do
    bash "$heavy" bash -c "echo $n >> '$tmp/order'; sleep 1.5" 2>/dev/null &
    sleep 0.3
done
wait
check "two slots: jobs still start in the order they asked" "1 2 3 4" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and no ticket is left behind" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
# --queue's guesses model both slots (heavy-queue-two-slots): slot 1's holder ("touch", 100 s) and slot 2's ("sleep", 30 s) end apart;
# the first waiting job takes slot 2 at about 30 s, the second slot 2 again at about 90 s (slot 1 still busy), and a whole-machine job
# waits for both, about 150 s. Adding them up one after another, as one slot does, would say 100, 160 and 220 s.
rm -f "$tmp"/s-* && : > "$tmp/order"
now=$(date +%s)
printf '%s\n' "$((now - 900))	$((now - 900))	$((now - 800))	0	/x	bash -c touch /a" \
    "$((now - 700))	$((now - 700))	$((now - 670))	0	/x	bash -c sleep 30" \
    "$((now - 600))	$((now - 600))	$((now - 540))	0	/x	bash -c echo x" \
    "$((now - 500))	$((now - 500))	$((now - 450))	0	/x	$tmp/bin/restart-test.sh" > "$tmp/two-slot-past.log"
bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 6" 2>/dev/null &
appears "$tmp/s-a"
bash "$heavy" bash -c "sleep 6; :" 2>/dev/null &
sleep 0.5
bash "$heavy" bash -c "echo 1 >> '$tmp/order'" 2>/dev/null &
sleep 0.3
bash "$heavy" bash -c "echo 2 >> '$tmp/order'" 2>/dev/null &
sleep 0.3
bash "$heavy" "$tmp/bin/restart-test.sh" > /dev/null 2>&1 &
sleep 0.5
out=$(VR_HEAVY_JOBLOG=$tmp/two-slot-past.log bash "$heavy" --queue 2>&1)
starts=$(sed -nE 's/^      guess: starts about .*\(in ([0-9]+)m([0-9]+)s\).*/\1 \2/p; s/^      guess: starts about .*\(in ([0-9]+)s\).*/0 \1/p' <<< "$out" \
    | while read -r m sec; do echo $((10#$m * 60 + 10#$sec)); done | paste -sd' ')
read -r g1 g2 g3 <<< "$starts"
check "two slots: the first waiting job starts when slot 2's shorter job ends" yes "$([ "${g1:-0}" -ge 25 ] && [ "${g1:-0}" -le 30 ] && echo yes || echo "no, $starts")"
check "the second takes that slot again, slot 1 still busy" yes "$([ "${g2:-0}" -ge 85 ] && [ "${g2:-0}" -le 90 ] && echo yes || echo "no, $starts")"
check "a whole-machine job waits for both slots" yes "$([ "${g3:-0}" -ge 145 ] && [ "${g3:-0}" -le 150 ] && echo yes || echo "no, $starts")"
check "and its guess says both slots" 1 "$(grep -c '^      guess: starts about .*, in both slots, runs about 50s' <<< "$out")"
wait
unset VR_HEAVY_SLOTS VR_HEAVY_MEM_GB

# --batch FILE runs the steps one after another in one hold, stopping at the first that fails (n1209e-idea-heavy-batch). A job that asks
# while the batch runs waits for the whole batch, not just its step.
: > "$tmp/order"
printf '%s\n' "# a lane's batch" "touch '$tmp/b-started'; sleep 1; echo one >> '$tmp/order'" "" "   echo two >> '$tmp/order'" \
    "echo \"\$VR_HEAVY_HELD\" >> '$tmp/order'" > "$tmp/batch-ok"
bash "$heavy" --batch "$tmp/batch-ok" > "$tmp/batch-ok.out" 2>&1 &
batch=$!
appears "$tmp/b-started"
bash "$heavy" bash -c "echo after >> '$tmp/order'" 2>/dev/null &
wait "$batch"; status=$?
wait
check "--batch runs its steps in order, in the hold, and a job asking meanwhile waits for all of them" "one two 1 after" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "a batch that passes exits 0" 0 "$status"
check "and says each step and the end" "3 1" "$(grep -c '^heavy-batch: step [0-9] of 3: ' "$tmp/batch-ok.out") $(grep -c '^heavy-batch: all 3 steps passed$' "$tmp/batch-ok.out")"
check "the batch is one job in the job log" 1 "$(grep -c 'heavy-batch\.sh .*batch-ok$' "$tmp/heavy-jobs.log")"
: > "$tmp/order"
printf '%s\n' "echo one >> '$tmp/order'" "echo two >> '$tmp/order'; exit 7" "echo three >> '$tmp/order'" > "$tmp/batch-stop"
bash "$heavy" --batch "$tmp/batch-stop" > "$tmp/batch-stop.out" 2>&1; status=$?
check "a batch stops at the first step that fails, with its status" "7 one two" "$status $(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and names the steps not run" 1 "$(grep -c '^heavy-batch: step 2 of 3 failed (exit 7); steps 3 to 3 not run$' "$tmp/batch-stop.out")"
before=$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)
# (A step that only names it, so a fault that lets it through runs it at once and fails this check, and never waits on the hold.)
printf '%s\n' "echo one >> '$tmp/order'" ": tools/heavy.sh true" > "$tmp/batch-nested"
: > "$tmp/order"
out=$(bash "$heavy" --batch "$tmp/batch-nested" 2>&1); status=$?
check "a step naming heavy.sh is refused before anything runs" "2 " "$status $(cat "$tmp/order")"
check "and says why" 1 "$(grep -c 'step 2 names tools/heavy.sh' <<< "$out")"
printf '# nothing here\n\n' > "$tmp/batch-empty"
check "a batch with no steps is refused" 2 "$(bash "$heavy" --batch "$tmp/batch-empty" >/dev/null 2>&1; echo $?)"
check "a missing batch file is refused" 2 "$(bash "$heavy" --batch "$tmp/no-such-batch" >/dev/null 2>&1; echo $?)"
check "and none of them takes a ticket" "$before" "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
# With two slots, a batch with a whole-machine step (a client look, a restart test) takes the whole machine.
: > "$tmp/order"
printf '%s\n' ": tools/restart-test.sh; echo \"\${VR_HEAVY_WHOLE:-none}\" >> '$tmp/order'" > "$tmp/batch-whole"
printf '%s\n' "echo \"\${VR_HEAVY_WHOLE:-none}\" >> '$tmp/order'" > "$tmp/batch-part"
VR_HEAVY_SLOTS=2 VR_HEAVY_MEM_GB=0 bash "$heavy" --batch "$tmp/batch-whole" 2>/dev/null
VR_HEAVY_SLOTS=2 VR_HEAVY_MEM_GB=0 bash "$heavy" --batch "$tmp/batch-part" 2>/dev/null
check "a batch with a whole-machine step takes both slots, one without does not" "1 none" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
# So does one whose step runs a script that does it (heavy-reads-scripts), named whole or from the folder a step went to, and that script
# as a command; not a script that only speaks of it in a comment, nor one in a tools/ folder, known by its name alone.
mkdir -p "$tmp/own" "$tmp/own/tools"
says="echo \"\${VR_HEAVY_WHOLE:-none}\" >> '$tmp/order'"
printf '#!/bin/sh\n: . tools/client-test/look_lib.sh\n%s\n' "$says" > "$tmp/own/look3.sh"
printf '#!/bin/sh\n  # not like tools/client-test/look_lib.sh\n%s\n' "$says" > "$tmp/own/speaks.sh"
printf '#!/bin/sh\n: tools/restart-test.sh\n%s\n' "$says" > "$tmp/own/tools/verify.sh"
while IFS='|' read -r want step; do
    : > "$tmp/order"
    printf '%s\n' "# tests" "$step" > "$tmp/batch-own"
    VR_HEAVY_SLOTS=2 VR_HEAVY_MEM_GB=0 bash "$heavy" --batch "$tmp/batch-own" 2>/dev/null
    check "a batch's step is read through its script: $step" "$want" "$(cat "$tmp/order")"
done <<EOF
1|bash $tmp/own/look3.sh
1|cd "$tmp/own" && bash look3.sh
none|bash $tmp/own/speaks.sh
none|bash $tmp/own/tools/verify.sh
EOF
# --queue says so of each waiting job: a batch by its steps, a script by what it runs.
appear() { for _ in $(seq 50); do [ "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)" -ge "$1" ] && return; sleep 0.1; done; }
rm -f "$tmp"/s-*
printf '%s\n' "bash $tmp/own/look3.sh" > "$tmp/batch-own"
export VR_HEAVY_SLOTS=2 VR_HEAVY_MEM_GB=0
bash "$heavy" bash -c "touch '$tmp/s-a'; sleep 3" 2>/dev/null &
appears "$tmp/s-a"
bash "$heavy" --batch "$tmp/batch-own" 2>/dev/null & appear 1
(cd "$tmp/own" && exec bash "$heavy" bash look3.sh 2>/dev/null) & appear 2
bash "$heavy" bash "$tmp/own/speaks.sh" 2>/dev/null & appear 3
check "--queue: a waiting batch and a script that need both slots say so, another does not" "yes yes no" \
    "$(bash "$heavy" --queue | grep '^      guess: ' | sed -E 's/.*, in both slots.*/yes/; /^yes$/!s/.*/no/' | paste -sd' ')"
wait
unset VR_HEAVY_SLOTS VR_HEAVY_MEM_GB

# A "go GOFILE [MINUTES]" step holds the batch, lock and all, until GOFILE exists, then removes it and goes on; "stop" in it ends the
# batch; with no go in time the batch stops with status 4 (n1209i-hud-ship-gate).
export VR_BATCH_GO_POLL=0.2
: > "$tmp/order"; rm -f "$tmp/go"
printf '%s\n' "echo one >> '$tmp/order'" "go $tmp/go 1" "echo two >> '$tmp/order'" > "$tmp/batch-go"
bash "$heavy" --batch "$tmp/batch-go" > "$tmp/batch-go.out" 2>&1 &
batch=$!
for _ in $(seq 1 50); do grep -q one "$tmp/order" && break; sleep 0.1; done
sleep 1
check "a go step holds the batch until its file is there" "one" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and says what it waits for" 1 "$(grep -c "^heavy-batch: waiting up to 1m for $tmp/go: touch it" "$tmp/batch-go.out")"
touch "$tmp/go"
wait "$batch"; status=$?
check "once it is, the batch goes on and passes" "0 one two" "$status $(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and the go file is used up" no "$([ -e "$tmp/go" ] && echo yes || echo no)"
: > "$tmp/order"; echo stop > "$tmp/go"
bash "$heavy" --batch "$tmp/batch-go" > "$tmp/batch-go.out" 2>&1; status=$?
check "'stop' in the go file ends the batch there" "1 one" "$status $(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and says so" 1 "$(grep -c '^heavy-batch: told to stop at step 2 of 3 .*; steps 3 to 3 not run$' "$tmp/batch-go.out")"
: > "$tmp/order"; rm -f "$tmp/go"
VR_BATCH_GO_SECONDS=1 bash "$heavy" --batch "$tmp/batch-go" > "$tmp/batch-go.out" 2>&1; status=$?
check "with no go in time the batch stops with status 4" "4 one" "$status $(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and says the rest is to queue again" 1 "$(grep -c '^heavy-batch: no go in 1m .*queue steps 3 to 3 again$' "$tmp/batch-go.out")"
for bad in "go" "go $tmp/go 11" "go $tmp/go 0" "go $tmp/go soon" "go $tmp/go 5 more"; do
    printf '%s\n' "echo one >> '$tmp/order'" "$bad" > "$tmp/batch-badgo"
    # (A one-second wait, so a fault that lets one through fails this check at once and never holds the run for minutes.)
    check "a go step '$bad' is refused before anything runs" 2 "$(VR_BATCH_GO_SECONDS=1 bash "$heavy" --batch "$tmp/batch-badgo" >/dev/null 2>&1; echo $?)"
done
unset VR_BATCH_GO_POLL

# --chain 'STEP' 'STEP' ... runs the steps under one ticket and one hold (n1130y-heavy-chain): a job that asks while the first step runs
# waits for the whole chain, not just that step, and a step that fails ends the chain with its status.
: > "$tmp/order"
rm -f "$tmp/c-started"
bash "$heavy" --chain "touch '$tmp/c-started'; sleep 1; echo one >> '$tmp/order'" "  echo two >> '$tmp/order'" \
    "echo \"\$VR_HEAVY_HELD\" >> '$tmp/order'" > "$tmp/chain-ok.out" 2>&1 &
chain=$!
appears "$tmp/c-started"
bash "$heavy" bash -c "echo after >> '$tmp/order'" 2>/dev/null &
later=$!
wait "$chain"; status=$?
wait "$later"
check "--chain runs its steps in order, in the hold, and a job asking meanwhile waits for all of them" "one two 1 after" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "a chain that passes exits 0 and says each step" "0 3" "$status $(grep -c '^heavy-batch: step [0-9] of 3: ' "$tmp/chain-ok.out")"
check "the chain is one job in the job log, its steps named" 1 "$(grep -c "heavy-batch\.sh chain: touch '$tmp/c-started'; sleep 1; echo one >> '$tmp/order' && echo two >> " "$tmp/heavy-jobs.log")"
: > "$tmp/order"
bash "$heavy" --chain "echo one >> '$tmp/order'" "echo two >> '$tmp/order'; exit 6" "echo three >> '$tmp/order'" > "$tmp/chain-stop.out" 2>&1; status=$?
check "a chain stops at the first step that fails, with its status" "6 one two" "$status $(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"
check "and names the steps not run" 1 "$(grep -c '^heavy-batch: step 2 of 3 failed (exit 6); steps 3 to 3 not run$' "$tmp/chain-stop.out")"
for bad in "" "   " "# a comment" $'echo a\necho b' ": tools/heavy.sh true"; do
    : > "$tmp/order"
    check "a chain with the step '${bad//$'\n'/\\n}' is refused before anything runs" "2 " \
        "$(bash "$heavy" --chain "echo ran >> '$tmp/order'" "$bad" >/dev/null 2>&1; echo $?) $(cat "$tmp/order")"
done
check "a chain with no steps is refused" 2 "$(bash "$heavy" --chain >/dev/null 2>&1; echo $?)"
check "no ticket is left behind by a chain" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
: > "$tmp/order"
VR_HEAVY_SLOTS=2 VR_HEAVY_MEM_GB=0 bash "$heavy" --chain "echo x" ": tools/restart-test.sh; echo \"\${VR_HEAVY_WHOLE:-none}\" >> '$tmp/order'" 2>/dev/null
VR_HEAVY_SLOTS=2 VR_HEAVY_MEM_GB=0 bash "$heavy" --chain "echo x" "echo \"\${VR_HEAVY_WHOLE:-none}\" >> '$tmp/order'" 2>/dev/null
check "a chain with a whole-machine step takes both slots, one without does not" "1 none" "$(tr '\n' ' ' < "$tmp/order" | sed 's/ $//')"

# --checks [FAULTS] runs a branch's checks: compile and fastTest in the light lane first (n1215l-idea-checks-light-first), then as one
# batch, in one hold, the fault checks and verify, stopping at the first that fails (n1213a-idea-heavy-batch-verify). A checkout of
# stand-ins: gradlew, fault.py and verify.sh each note that they ran; gradlew also notes "held" when it runs inside the heavy hold.
export VR_LIGHT_LOCK=$tmp/light.lock
mkdir -p "$tmp/co/tools" "$tmp/fa ults"
printf '#!/usr/bin/env bash\necho "gradlew $*${VR_HEAVY_HELD:+ held}" >> %q\nexit "${VR_TEST_GRADLE_EXIT:-0}"\n' "$tmp/co-order" > "$tmp/co/gradlew"
printf '#!/usr/bin/env bash\necho "fault $*" >> %q\n' "$tmp/co-order" > "$tmp/co/tools/fault.py"
printf '#!/usr/bin/env bash\necho verify >> %q\nexit "${VR_TEST_VERIFY_EXIT:-0}"\n' "$tmp/co-order" > "$tmp/co/tools/verify.sh"
chmod +x "$tmp/co/gradlew" "$tmp/co/tools/fault.py" "$tmp/co/tools/verify.sh"
echo '# faults' > "$tmp/fa ults/f.txt"
check "--checks with a faults file prints compile and fastTest in the light lane, then the faults and verify" \
    "light: ./gradlew compileTestJava fastTest -q|tools/fault.py --file $(printf %q "$tmp/fa ults/f.txt")|tools/verify.sh" \
    "$(cd "$tmp/co" && VR_CHECKS_PRINT=1 bash "$heavy" --checks "$tmp/fa ults/f.txt" | tr '\n' '|' | sed 's/|$//')"
check "--checks with none leaves the fault step out" "light: ./gradlew compileTestJava fastTest -q|tools/verify.sh" \
    "$(cd "$tmp/co" && VR_CHECKS_PRINT=1 bash "$heavy" --checks | tr '\n' '|' | sed 's/|$//')"
: > "$tmp/co-order"
(cd "$tmp/co" && bash "$heavy" --checks "$tmp/fa ults/f.txt" > "$tmp/co.out" 2>&1); status=$?
check "--checks runs all three in order and passes" "0|gradlew compileTestJava fastTest -q|fault --file $tmp/fa ults/f.txt|verify" \
    "$status|$(tr '\n' '|' < "$tmp/co-order" | sed 's/|$//')"
check "as one batch: one job in the job log" 1 "$(grep -c 'heavy-batch\.sh .*heavy-checks\.batch$' "$tmp/heavy-jobs.log")"
check "and the batch holds no compile step" 0 "$(grep -c gradlew "$tmp/co/build/heavy-checks.batch")"
: > "$tmp/co-order"
(cd "$tmp/co" && VR_TEST_GRADLE_EXIT=5 bash "$heavy" --checks "$tmp/fa ults/f.txt" > "$tmp/co.out" 2>&1); status=$?
check "a failing compile or fastTest fails --checks with its status before the queue" "5|gradlew compileTestJava fastTest -q|1" \
    "$status|$(tr '\n' '|' < "$tmp/co-order" | sed 's/|$//')|$(grep -c 'heavy-batch\.sh .*heavy-checks\.batch$' "$tmp/heavy-jobs.log")"
check "and says nothing was queued" 1 "$(grep -c 'failed in the light lane (status 5); nothing was queued' "$tmp/co.out")"
# The light step takes the light lane's lock: with another light job holding it, --checks waits there.
flock "$tmp/light.lock" sleep 1 &
light_holder=$!
sleep 0.3
(cd "$tmp/co" && bash "$heavy" --checks > "$tmp/co.out" 2>&1); status=$?
wait "$light_holder"
check "the compile and fastTest step waits on the light lane's lock" "0|1" "$status|$(grep -c '^light.sh: waiting for another light job' "$tmp/co.out")"
: > "$tmp/co-order"
(cd "$tmp/co" && VR_TEST_VERIFY_EXIT=3 bash "$heavy" --checks > /dev/null 2>&1); status=$?
check "a failing verify fails --checks with its status" "3|gradlew compileTestJava fastTest -q|verify" "$status|$(tr '\n' '|' < "$tmp/co-order" | sed 's/|$//')"
check "--checks refuses a faults file it cannot read" 2 "$(cd "$tmp/co" && bash "$heavy" --checks "$tmp/no-such-faults" >/dev/null 2>&1; echo $?)"
check "--checks refuses outside a checkout's top" 2 "$(cd "$tmp" && bash "$heavy" --checks >/dev/null 2>&1; echo $?)"
check "and takes no ticket when it refuses" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
# A stale known-issues list is refused before a ticket (n1214h-idea-heavy-known-issues); a fresh one goes on to the steps.
printf 'import os, sys\nsys.exit(int(os.environ.get("VR_TEST_KI_EXIT", "0")) if sys.argv[1:] == ["--check"] else 9)\n' > "$tmp/co/tools/known_issues.py"
: > "$tmp/co-order"
check "--checks refuses a stale known-issues list" 2 "$(cd "$tmp/co" && VR_TEST_KI_EXIT=1 bash "$heavy" --checks >/dev/null 2>&1; echo $?)"
check "and runs no step and takes no ticket" "0|0" "$(wc -l < "$tmp/co-order")|$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
(cd "$tmp/co" && bash "$heavy" --checks > /dev/null 2>&1); status=$?
check "a list in step goes on to the steps" "0|gradlew compileTestJava fastTest -q|verify" "$status|$(tr '\n' '|' < "$tmp/co-order" | sed 's/|$//')"

# A ship whose branch misses a Closes line is refused before it takes a ticket (n1216b-idea-ship-closes-refuse): heavy.sh asks the
# ship's own checkout's tools/closes_check.py, and a ship it passes runs as any job.
mkdir -p "$tmp/sc/tools"
printf '#!/bin/sh\necho shipped >> "%s/sc-ran"\n' "$tmp" > "$tmp/sc/tools/ship.sh"
chmod +x "$tmp/sc/tools/ship.sh"
printf 'import os, sys\nsys.exit(int(os.environ.get("VR_TEST_CLOSES_EXIT", "0")))\n' > "$tmp/sc/tools/closes_check.py"
rm -f "$tmp/sc-ran"
check "a ship missing its Closes line is refused before the queue" 1 "$(cd "$tmp/sc" && VR_TEST_CLOSES_EXIT=1 bash "$heavy" bash tools/ship.sh a b c >/dev/null 2>&1; echo $?)"
check "and runs nothing and takes no ticket" "no|0" "$([ -e "$tmp/sc-ran" ] && echo ran || echo no)|$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
check "a ship with its Closes line runs" "0|shipped" "$(cd "$tmp/sc" && bash "$heavy" tools/ship.sh a b c >/dev/null 2>&1; echo $?)|$(cat "$tmp/sc-ran" 2>/dev/null)"

# A ship that will run the look check takes the whole machine (n1216b-idea-look-guard): heavy.sh asks tools/look_guard.py due.
printf '#!/bin/sh\necho "whole=${VR_HEAVY_WHOLE:-}" >> "%s/sc-ran"\n' "$tmp" > "$tmp/sc/tools/ship.sh"
printf 'import os, sys\nsys.exit(int(os.environ.get("VR_TEST_LOOK_EXIT", "1")))\n' > "$tmp/sc/tools/look_guard.py"
rm -f "$tmp/sc-ran"
(cd "$tmp/sc" && VR_TEST_LOOK_EXIT=0 bash "$heavy" tools/ship.sh a b c >/dev/null 2>&1)
(cd "$tmp/sc" && bash "$heavy" tools/ship.sh a b c >/dev/null 2>&1)
(cd "$tmp/sc" && VR_TEST_LOOK_EXIT=0 SHIP_LOOKS=skip bash "$heavy" tools/ship.sh a b c >/dev/null 2>&1)
check "a ship due a look check is whole-machine; one not due, or skipping it, is not" "whole=1|whole=|whole=" "$(tr '\n' '|' < "$tmp/sc-ran" | sed 's/|$//')"

# A ship, or a landing script that calls one, runs the unit tests fastTest leaves out before it takes a ticket (q-hrvh1): a stand-in light.sh
# writes down what it was asked and fails while $VR_TEST_SLOW_EXIT is set.
git init -q "$tmp/su" && (cd "$tmp/su" && git config user.email t@t && git config user.name t && mkdir -p tools src \
    && printf "tasks.register('slowUnitTest')\n" > build.gradle \
    && printf '#!/bin/sh\necho "light $*" >> "%s/su-ran"\nexit "${VR_TEST_SLOW_EXIT:-0}"\n' "$tmp" > tools/light.sh \
    && printf '#!/bin/sh\necho shipped >> "%s/su-ran"\n' "$tmp" > tools/ship.sh && chmod +x tools/*.sh \
    && printf 'exec tools/ship.sh a b c\n' > "$tmp/su-land.sh" && printf '# not tools/ship.sh\ntrue\n' > "$tmp/su-other.sh" \
    && git add -A && git commit -qm base && git update-ref refs/remotes/origin/main HEAD \
    && echo a > src/A.java && git add -A && git commit -qm change)
su() { rm -f "$tmp/su-ran"; (cd "$tmp/su" && env -u VR_HEAVY_HELD bash "$heavy" "$@" >/dev/null 2>&1); echo "$?|$(cat "$tmp/su-ran" 2>/dev/null | tr '\n' '|')"; }
check "a ship runs the slow unit tests first" "0|light ./gradlew slowUnitTest -q|shipped|" "$(su tools/ship.sh a b c)"
check "so does a landing script" "0|light ./gradlew slowUnitTest -q|shipped|" "$(su bash "$tmp/su-land.sh")"
check "a failed one ships nothing" "1|light ./gradlew slowUnitTest -q|" "$(VR_TEST_SLOW_EXIT=1 su bash "$tmp/su-land.sh")"
check "and takes no ticket" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"
check "VR_SLOW_TESTS=skip leaves them out" "0|shipped|" "$(VR_SLOW_TESTS=skip su tools/ship.sh a b c)"
check "a script that only names the ship in a comment is no landing" "0|" "$(su bash "$tmp/su-other.sh")"
(cd "$tmp/su" && git update-ref refs/remotes/origin/main HEAD && echo d > d.md && git add -A && git commit -qm docs)
check "a docs branch goes straight to the queue" "0|shipped|" "$(su tools/ship.sh a b c)"

# A ship whose note the fold would refuse takes no ticket (n1226z-i-fold-check-first): the real progress_fold.py, on a committed note, one
# not committed yet, and a landing script.
git init -q "$tmp/sn" && (cd "$tmp/sn" && git config user.email t@t && git config user.name t && mkdir -p tools docs/progress \
    && cp "$(dirname "$heavy")/progress_fold.py" tools/ && echo guide > docs/progress/README.md && echo "no heading" > docs/progress/old.md \
    && printf '#!/bin/sh\necho shipped >> "%s/sn-ran"\n' "$tmp" > tools/ship.sh && chmod +x tools/ship.sh \
    && printf 'exec tools/ship.sh a b c\n' > "$tmp/sn-land.sh" \
    && git add -A && git commit -qm base && git update-ref refs/remotes/origin/main HEAD)
sn() { rm -f "$tmp/sn-ran"; (cd "$tmp/sn" && bash "$heavy" "$@" >/dev/null 2>"$tmp/sn-err"); echo "$?|$(cat "$tmp/sn-ran" 2>/dev/null)"; }
check "a ship with no note of its own runs, whatever an old note holds" "0|shipped" "$(sn tools/ship.sh a b c)"
printf '## Fine (2026-12-26)\n- It works.\n' > "$tmp/sn/docs/progress/new.md"
check "a ship with a good note runs" "0|shipped" "$(sn tools/ship.sh a b c)"
printf '## Fine (2026-12-26)\n- It works.\n\n## Ideas for the owner\n- An idea with no id.\n' > "$tmp/sn/docs/progress/new.md"
check "a note the fold refuses, not committed yet, ships nothing" "1|" "$(sn tools/ship.sh a b c)"
check "and says so" 1 "$(grep -c 'the fold would refuse this branch' "$tmp/sn-err")"
check "nor through a landing script" "1|" "$(sn bash "$tmp/sn-land.sh")"
(cd "$tmp/sn" && git add -A && git commit -qm note)
check "nor once it is committed" "1|" "$(sn tools/ship.sh a b c)"
check "and takes no ticket" 0 "$(ls "$tmp/heavy.lock.queue" 2>/dev/null | wc -l)"

# A holder still waiting for the Android build says so (n1201d-queue-android-wait): a stand-in Android build (its command line is
# what heavy.sh looks for), a job that takes the lock and waits in that loop, and --queue's lines; then the stand-in ends and the job runs.
bash -c 'exec -a anvil/gradle/wrapper sleep 40' &
android=$!
rm -f "$tmp/android-ran"
bash "$heavy" touch "$tmp/android-ran" 2>/dev/null &
android_job=$!
out=""
for _ in $(seq 1 50); do
    out=$(bash "$heavy" --queue 2>&1)
    grep -q 'waiting for the Android build' <<< "$out" && break
    sleep 0.2
done
check "a holder in the Android build's wait says its command has not started" 1 \
    "$(grep -c '^        waiting for the Android build in the other session: its command has not started$' <<< "$out")"
kill "$android"; wait "$android" 2>/dev/null
wait "$android_job"
check "and runs once that build ends" yes "$([ -e "$tmp/android-ran" ] && echo yes || echo no)"
# A holder that got past the wait before the Android build started runs its command: it does not say it waits, with that build up.
hold 3
bash -c 'exec -a anvil/gradle/wrapper sleep 40' &
android=$!
sleep 0.3
out=$(bash "$heavy" --queue 2>&1)
check "a holder running its command does not say it waits, an Android build up" 0 "$(grep -c 'waiting for the Android build' <<< "$out")"
kill "$android"; wait "$android" 2>/dev/null
wait

# A real lock where stat's device is not the one /proc/locks prints (n1201d-heavy-test-real-btrfs): the stand-in table above copies
# that kernel's split; this asks the kernel itself, with a lock under the checkout's build/ when it is on btrfs or overlayfs and /tmp is
# not (the Omen's build/ is btrfs). Elsewhere it says it was skipped, and why.
build_fs=$(mkdir -p build && stat -f -c %T build 2>/dev/null)
case "$build_fs:$(stat -f -c %T "$tmp" 2>/dev/null)" in
    btrfs:btrfs|overlayfs:overlayfs) echo "skip: a real lock on $build_fs (/tmp is $build_fs too: the stand-in table covers it)" ;;
    btrfs:*|overlayfs:*)
        real=$(mktemp -d build/test-heavy-real.XXXXXX)
        trap 'kill $(jobs -p) 2>/dev/null; rm -rf "$tmp" "$PWD/$real"' EXIT
        saved_lock=$VR_HEAVY_LOCK
        export VR_HEAVY_LOCK=$PWD/$real/heavy.lock
        hold 4
        holder=$!
        out=$(bash "$heavy" --queue 2>&1)
        check "a real lock on $build_fs: the kernel's table names its holder" 1 \
            "$(grep -cE "^lock: +HELD .* by pid $holder for [0-9]+s, in [^:]+: bash -c touch " <<< "$out")"
        wait "$holder"
        out=$(bash "$heavy" --queue 2>&1)
        check "and once it ends, the lock reads free" 1 "$(grep -c '^lock: *free' <<< "$out")"
        export VR_HEAVY_LOCK=$saved_lock
        rm -rf "$real" ;;
    *) echo "skip: a real lock on a file system stat and /proc/locks agree on (build/ is ${build_fs:-unknown})" ;;
esac

[ "$fails" -eq 0 ] && echo "ok heavy.sh"
exit "$fails"

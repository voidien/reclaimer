#!/usr/bin/env bash
# Runs one heavy job at a time on this machine, across every checkout, worktree and session: a Gradle build, a GameTest run, the
# client, tools/verify.sh, tools/land.sh or tools/ci-local.sh. Two side by side ran the machine out of memory on 2026-11-02
# (docs/machine.md). It also waits for the Android build in the other session, which doesn't take this lock.
#
#   tools/heavy.sh tools/verify.sh
#   tools/heavy.sh ./gradlew compileJava
#
# Two slots (the owner, 2026-12-09, heavy-two-slots: "open the heavy queue up potentially to two at a time, as long as it's within
# the memory budget"). The machine's file ~/.config/void-reclaimer/heavy-slots holds the number of slots, 1 or 2 (absent: 1, and
# anything over 2 is 2); VR_HEAVY_SLOTS overrides it, for a test. ~/.config/void-reclaimer/heavy-mem-gb holds the memory budget in
# GB (absent: 12; VR_HEAVY_MEM_GB overrides it; VR_HEAVY_CONF_DIR moves the folder and VR_HEAVY_MEMINFO the meminfo read, for a test).
# Slot 2 is a second lock file, the lock's name with ".2". With one slot nothing below changes: slot 2 is never taken. With two, the
# job at the head of the queue takes slot 1 when it is free, else slot 2, but a job that would run beside another (either way round)
# goes only when MemAvailable in /proc/meminfo is at least the budget, read again every 2 seconds while it waits; it keeps its ticket
# meanwhile, so no job behind it passes it, and each hold is a "memory-hold" line in the job log (below) and one on stderr. A
# whole-machine job takes both slots, waiting until both are free, and keeps its place in the queue as any job does: the full CI
# (tools/ci-local.sh), a restart test or batch (tools/restart-test.sh, tools/restart-batch.sh) and the test client
# (tools/client-test/quick.sh, look.sh, look-regress.sh, look_lib.sh, a Gradle runClient), found by those names in the command, in a batch's steps
# and in a script of one's own that either runs (heavy-reads-scripts, 2026-12-22); VR_HEAVY_WHOLE=1 makes any job one.
# tools/showcase.sh, which takes the lock itself, takes both too, and `quick.sh idle` counts a job in either slot. With two slots the
# guesses of --queue model both (heavy-queue-two-slots, n1209e-idea-queue-two-slot-guess): each slot is free when its holder's guessed
# end comes, a waiting job starts when the first slot is free (a whole-machine job when both are) and keeps that slot (both) for its
# kind's median. They assume the memory gate lets a job go beside another, so they can be early when memory is short.
#
# A ship (tools/ship.sh anywhere in the command) is asked its checkout's tools/closes_check.py first, and one it refuses takes no ticket.
# So is one whose notes the fold would refuse (tools/progress_fold.py --check, on the notes the branch adds or changes, committed or not;
# n1226z-i-fold-check-first), also when the command is a landing script that calls tools/ship.sh.
# A ship that will run the look check (tools/look_guard.py due) is a whole-machine job.
#
# The command sees VR_HEAVY_HELD=1, so a tool that takes this lock itself (tools/gametest-warm.sh) does not wait for its own caller.
#
# The lock is /tmp/void-reclaimer-heavy.lock (VR_HEAVY_LOCK moves it, for a test). flock -o keeps it out of the command, so a Gradle
# daemon the command starts doesn't hold it after the command ends.
#
# Jobs are served in the order they asked (the owner's answer of 2026-11-26, t1126a-heavy-queue-fifo). flock alone wakes any waiter:
# six jobs queued in order once ran in another order, a client look that was meant to come before a ship waited 40 minutes behind
# it, and a ship meant for later ran first. So a job first takes a ticket, a file named by the time it asked and its process id in
# "$lock.queue/", and goes to the flock only when its ticket is the oldest of a live job. The ticket goes the moment the job holds the
# lock. A ticket whose job is gone (killed, or its process id taken by another program) is dropped by whoever waits behind it; so is
# one older than VR_HEAVY_TICKET_MAX_MINUTES (720). A job that cannot make a ticket (no room to write one) goes to the flock as it
# always did, and a caller that does not use this script (tools/showcase.sh) still takes the flock by chance, as before.
#
# A waiting job says on stderr what it waits for, naming that job as --queue does (n1201d-wait-line-names-job): "heavy.sh: 2 in the
# queue, behind pid 1221856, in ~/Projects/reclaimer-w3: tools/verify.sh", or "heavy.sh: waiting for another heavy job to finish:
# pid 1221800, in FOLDER: COMMAND" when the job holding the lock is the one it waits on. Only the words changed; the order is the tickets'.
#
#   tools/heavy.sh --queue
#
# shows the queue without joining it (the owner, 2026-12-01): whether the lock is held and by which job (its process id, folder,
# command and how long it has held it), slot 2 likewise on a "slot 2:" line (with two slots, or while slot 2 is held), then each ticket oldest first with its age, process id, folder and command, a dead one marked
# and left where it is, then a count. It reads the lock's holder from the kernel's table of locks (/proc/locks), so it never takes the
# lock, not even for a moment, and it makes no ticket and drops none; it is handled before anything else, and exits 0.
#
#   tools/heavy.sh --batch FILE
#
# runs FILE's steps, a shell command a line, one after another in one hold, stopping at the first that fails (n1209e-idea-heavy-batch):
# a lane's look, fault checks and landings queue once, not once each. tools/heavy-batch.sh runs them and says how FILE is read; FILE
# is checked before a ticket is taken (no steps, or a step naming heavy.sh, is refused with status 2), and the batch is a whole-machine
# job when any step's text names one.
#
#   tools/heavy.sh --chain 'STEP' 'STEP' ...
#
# runs the steps, each a shell command in one argument, one after another under one ticket and one hold, stopping at the first that
# fails with its status (the owner's n1130y-heavy-chain: on 2026-11-30b a ship chained after another as `heavy.sh A && heavy.sh B`
# took a new ticket at the back for B and waited behind eight jobs queued while A ran, about an hour). It is --batch with the steps
# given on the line: they are written one a line to "$lock.chains/PID.batch" (old ones go after two days) and run by
# tools/heavy-batch.sh, so a step may be "go GOFILE [MINUTES]" and a step naming heavy.sh is refused. A step that is empty, holds a
# line break or starts with "#" is refused too (status 2, no ticket), as is a chain with no steps. The job log has one line for the
# chain, its command "heavy-batch.sh chain: STEP && STEP ..." (its kind heavy-batch.sh, as a batch's), and the chain takes the whole
# machine when any step's text names a whole-machine job.
#
#   tools/heavy.sh --checks [FAULTS_FILE]
#
# a branch's checks as one batch, one place in the queue (the owner's "Build it" on n1213a-idea-heavy-batch-verify, 2026-12-13: a
# builder queued its fault checks and its verify apart, 20 to 40 minutes a wait each): `./gradlew compileTestJava fastTest -q` first, in
# the light lane (tools/light.sh, no ticket: n1215l-idea-checks-light-first, so a compile error shows before the queue, not after it),
# then in one hold `tools/fault.py --file FAULTS_FILE` when one is given and `tools/verify.sh`, stopping at the first that fails, as
# --batch does; a failed light step queues nothing and exits with its status. Run it at a checkout's top (it refuses, status 2, where
# there is no tools/verify.sh, when FAULTS_FILE cannot be read, or when `python3 tools/known_issues.py --check` fails: checked before a
# ticket, n1214h-idea-heavy-known-issues). The held steps are written to build/heavy-checks.batch first; VR_CHECKS_PRINT=1 prints the
# light step ("light: ...") and the held ones and exits 0 with no ticket (for a test).
#
#   tools/heavy.sh -h | --help
#
# prints the usage and exits 0, with no ticket; any other first word starting with "-" is refused (status 2), also with no ticket.
#
#   tools/heavy.sh --wait TARGET [SECONDS]
#
# waits for a heavy job for at most SECONDS (default 240, at most 270) and prints one line, so an agent that queued a job in the
# background can look at it every few minutes instead of sitting idle until it is told: the agent's prompt cache lives 5 minutes, and
# an idle wait of 15 to 60 minutes makes the next turn rewrite its whole context (the owner, 2026-12-03, heavy-wait-warm). TARGET is
# the job's log file, for a job in either slot (what a background run writes to; found by the process that has it open as its output, or, once the job is gone,
# by the record it left) or a process id (that of tools/heavy.sh, or of a shell that started it). It returns when the job is done or
# the time is up, with "queued, position N of M (ahead: ...)", "running for 3m05s, in FOLDER: COMMAND", "running, not at the heavy
# lock: pid P, ..." (a script around heavy.sh, between or after its heavy steps: never done while it still writes), or "done: exit S" (S is
# "unknown" for a job killed while it queued or with SIGKILL) followed by the log's last 8 lines; "none: ..." with status 3 when no
# job has that log or pid. Run it in the foreground with the Bash tool's timeout at 300000 ms (its default, 120000, ends the 240 s
# wait early with no line). It never joins the queue, takes no ticket and no lock, drops no ticket and kills nothing: it reads /proc,
# the queue's file names and the lock's table, as --queue does. A job that got the lock leaves "$lock.done/PID" (status, end time
# and its output file, tab separated) as it ends, for --wait to read; files older than two days go with the next job's. With no
# job log (VR_HEAVY_JOBLOG empty) the record is not written either.
#
# Each job that got the lock leaves one line in the job log (n1201g-heavy-job-log), /tmp/void-reclaimer-heavy-jobs.log beside the
# machine's lock (the lock's name with "-jobs.log" for ".lock", so a test's own lock has its own log; VR_HEAVY_JOBLOG names another
# file, an empty value writes none). Its fields, split by tabs: when the job asked (seconds since 1970), when it got the lock and could
# start (after any wait for the Android build, which counts as waited), when it
# ended, its exit status ("killed" when a TERM, INT or HUP reached the job's shell), the folder it ran in and its command (cut to 200
# characters, tabs and newlines made spaces). The line is written as the job ends, by a trap in the shell that holds the lock, so it
# is one printf appended while no other job can append; a job killed with SIGKILL, or killed while it still waited, leaves no line.
# The log is cut to its last 2,000 lines (VR_HEAVY_JOBLOG_LINES) whenever a job's line takes it past that, also under the lock.
# The command runs as the child of that shell, no longer in its place (exec), so the shell can write the line after it.
#
#   tools/heavy.sh --log [--since YYYY-MM-DD]
#
# reads the log: how many jobs, the minutes they ran and waited, the longest waits, the kinds of job that ran longest and, when there
# were any, the memory holds (how many, and the least MemAvailable one saw), to tune the budget by. A "memory-hold" line is no job's. --queue
# also reads it, to guess when the holder ends and when each waiting job starts: from the median run time of the last 15 jobs of the
# same kind (the command with its paths and filters taken off: "gradlew build", "gametest.sh main", "fault.py", "ship.sh").
set -u
lock=${VR_HEAVY_LOCK:-/tmp/void-reclaimer-heavy.lock}
queue="$lock.queue"
joblog=${VR_HEAVY_JOBLOG-${lock%.lock}-jobs.log}
joblog_lines=${VR_HEAVY_JOBLOG_LINES:-2000}
case "$joblog_lines" in '' | *[!0-9]* | 0) joblog_lines=2000 ;; esac
ticket_max_minutes=${VR_HEAVY_TICKET_MAX_MINUTES:-720}
proc_locks=${VR_HEAVY_PROC_LOCKS:-/proc/locks}
# The slots (heavy-two-slots, 2026-12-09): the machine's files in ~/.config/void-reclaimer/ (VR_HEAVY_CONF_DIR moves the folder),
# each one whole number; an absent, empty or unreadable file is the default. VR_HEAVY_SLOTS and VR_HEAVY_MEM_GB override them.
conf_dir=${VR_HEAVY_CONF_DIR:-$HOME/.config/void-reclaimer}
read_conf() { # NAME DEFAULT
    local v="" rest
    [ -r "$conf_dir/$1" ] && read -r v rest < "$conf_dir/$1" 2>/dev/null
    case "$v" in '' | *[!0-9]* | ?????*) echo "$2" ;; *) echo "$((10#$v))" ;; esac
}
slots=${VR_HEAVY_SLOTS:-$(read_conf heavy-slots 1)}
case "$slots" in '' | *[!0-9]* | 0) slots=1 ;; 1) ;; *) slots=2 ;; esac
mem_gb=${VR_HEAVY_MEM_GB:-$(read_conf heavy-mem-gb 12)}
case "$mem_gb" in '' | *[!0-9]* | ???????*) mem_gb=12 ;; *) mem_gb=$((10#$mem_gb)) ;; esac
meminfo=${VR_HEAVY_MEMINFO:-/proc/meminfo}
lock2="$lock.2"
# MemAvailable in kB, or nothing when it cannot be read (then the gate lets the job go: it cannot tell).
mem_kb() { awk '$1 == "MemAvailable:" { print $2; exit }' "$meminfo" 2>/dev/null; }
# "9.8" for a number of kB, in GB with one decimal.
gb() { awk -v k="$1" 'BEGIN { printf "%.1f", k / 1048576 }'; }
# Whether the command takes the whole machine, both slots: the full CI, a restart test or batch, the test client (heavy-two-slots).
# VR_HEAVY_WHOLE=1 says so for any command. A script of one's own ("bash look3.sh", as a command or in a batch) counts as what it runs, and
# a waiting batch as its steps (heavy-reads-scripts): a look started that way ran as a one-slot job beside another client, which cost it its
# turn. Read one level deep and without its comment lines; a script under a tools/ folder is known by its name alone (verify.sh names restart tests it
# does not run).
whole_re='(^|[[:space:]/:"'"'"'])(ci-local\.sh|restart-batch\.sh|restart-test\.sh|client-test/quick\.sh|client-test/look\.sh|client-test/look-regress\.sh|client-test/look_lib\.sh|runClient)([[:space:];&|"'"'"']|$)'
whole_in() { # TEXT [FOLDER, default this one]: whether a job of this text is a whole-machine one, its relative names from FOLDER
    local home=${2:-$PWD} dir line words word last file
    [[ " ${1//$'\n'/ } " =~ $whole_re ]] && return 0
    while IFS= read -r line; do
        [[ $line =~ ^[[:space:]]*# ]] && continue
        dir=$home last=""
        read -ra words <<< "$line"
        for word in "${words[@]}"; do
            word=${word//[\"\'\;\&\|\(\)]/}
            file=${word/#\~/$HOME}
            [[ $file = /* ]] || file=$dir/$file
            case "$last" in
                cd) dir=$file ;;
                --batch | heavy-batch.sh | */heavy-batch.sh)
                    if [ -f "$file" ] && [ -r "$file" ] && whole_in "$(< "$file")" "$home"; then return 0; fi ;;
                *) case "$file" in
                    */tools/*) ;;
                    *.sh)
                        if [ -f "$file" ] && [ -r "$file" ] \
                            && [[ " $(grep -vE '^[[:space:]]*#' "$file" | tr '\n' ' ') " =~ $whole_re ]]; then return 0; fi ;;
                esac ;;
            esac
            last=$word
        done
    done <<< "$1"
    return 1
}
whole_machine() { [ -n "${VR_HEAVY_WHOLE:-}" ] || whole_in "$*"; }
usage() { # [status]: 2 (the default) prints to stderr, 0 (asked for with -h or --help) to stdout
    local status=${1:-2}
    {
        echo "usage: tools/heavy.sh COMMAND [ARGS...]   runs COMMAND as a heavy job on this machine (one at a time, or two within a memory"
        echo "                                          budget: ~/.config/void-reclaimer/heavy-slots and heavy-mem-gb)"
        echo "       tools/heavy.sh --queue             shows the lock's holder and the queue, without joining it"
        echo "       tools/heavy.sh --log [--since YYYY-MM-DD]   totals from the job log: jobs, minutes run and waited, longest waits"
        echo "       tools/heavy.sh --wait TARGET [SECONDS]   waits at most SECONDS (default 240, at most 270) for the job whose log file or"
        echo "                                          process id is TARGET, then says queued, running or done; joins nothing"
        echo "       tools/heavy.sh --batch FILE        runs FILE's steps (a command a line) one after another in one hold, stopping at the"
        echo "                                          first that fails (tools/heavy-batch.sh)"
        echo "       tools/heavy.sh --chain 'STEP' 'STEP' ...   runs the steps (a shell command each) one after another under one ticket"
        echo "                                          and one hold, stopping at the first that fails, as --batch does"
        echo "       tools/heavy.sh --checks [FAULTS]   a branch's checks: compile and fastTest in the light lane, then in one hold"
        echo "                                          fault.py --file FAULTS and tools/verify.sh, stopping at the first that fails"
        echo "       tools/heavy.sh -h | --help         this text"
    } >&"$(( status == 0 ? 1 : 2 ))"
    exit "$status"
}

# A ticket is "<nanoseconds since 1970>-<process id>": the same width until the year 2286, so a plain sort is the order they asked in.
alive() {
    local pid=${1##*-}
    case "$pid" in '' | *[!0-9]*) return 1 ;; esac
    kill -0 "$pid" 2>/dev/null || return 1
    # The process of a ticket is this script, then the flock that replaces it: both name heavy. Another program that took the number
    # since is not a job, and must not hold the queue.
    if [ -r "/proc/$pid/cmdline" ]; then
        tr '\0' ' ' < "/proc/$pid/cmdline" 2>/dev/null | grep -q 'heavy' || return 1
    fi
    return 0
}

# The oldest ticket of a live job, with the dead and the very old ones dropped on the way. Empty when the queue is.
oldest() {
    local t
    find "$queue" -maxdepth 1 -type f -mmin "+$ticket_max_minutes" -delete 2>/dev/null
    for t in $(ls "$queue" 2>/dev/null | sort); do
        if alive "$t"; then
            echo "$t"
            return
        fi
        rm -f "$queue/$t"
    done
}

# --queue's parts. A length of time, short: 42s, 3m05s, 2h10m, 3d04h.
span() {
    local s=$1
    [ "$s" -ge 0 ] 2>/dev/null || s=0
    if [ "$s" -lt 60 ]; then echo "${s}s"
    elif [ "$s" -lt 3600 ]; then printf '%dm%02ds\n' $((s / 60)) $((s % 60))
    elif [ "$s" -lt 172800 ]; then printf '%dh%02dm\n' $((s / 3600)) $((s % 3600 / 60))
    else printf '%dd%02dh\n' $((s / 86400)) $((s % 86400 / 3600)); fi
}

# How long a process has run, in seconds; empty when it is gone.
ran() { ps -o etimes= -p "$1" 2>/dev/null | tr -d ' '; }

# Where a process runs and what for: "in FOLDER: COMMAND", the command being what follows heavy.sh (a job still in the queue) or the
# "heavy" that names flock's inner shell (a job at the lock, or holding it), on one line and cut to 80 characters.
job() {
    local dir text
    dir=$(readlink "/proc/$1/cwd" 2>/dev/null) || dir="?"
    case "$dir" in "$HOME"/*) dir="~${dir#"$HOME"}" ;; esac
    text=$(command_of "$1")
    # A path in a session's own folder under /tmp (/tmp/claude-1000/s/ID/scratchpad/x.sh) is its file name alone, ".../x.sh", before
    # the cut, so a job run from a scratchpad still shows what it runs (n1201g-job-short-scratch-path).
    case "$text" in */tmp/claude-*) text=$(sed -E 's#/tmp/claude-[^[:space:]]*/([^/[:space:]]+)#.../\1#g' <<< "$text") ;; esac
    [ "${#text}" -le 80 ] || text="${text:0:77}..."
    echo "in $dir: ${text:-?}"
}

# A process's command, whole and on one line: what follows heavy.sh or flock's "heavy", as job() shows it before the cut.
command_of() {
    local args=() i text
    mapfile -d '' -t args 2>/dev/null < "/proc/$1/cmdline"
    for i in "${!args[@]}"; do
        case "${args[$i]}" in heavy | heavy.sh | */heavy.sh) args=("${args[@]:i+1}"); break ;; esac
    done
    text="${args[*]}"
    echo "${text//[$'\n\t\r']/ }"
}

# A waiting job's words for the job it waits on: ", in FOLDER: COMMAND" as job() gives it, or nothing when this shell cannot see that
# process (another user's, whose command can be read but not its folder, or gone since), so the line still names its process id and no "?".
named() { [ -r "/proc/$1/cmdline" ] && [ -r "/proc/$1/cwd" ] && echo ", $(job "$1")"; }

# The lock's lines in the kernel's table of locks, read so that the lock is never taken to find out: "held PID" for its holder and
# "waits PID" for each process at the flock. A line of /proc/locks reads "1: FLOCK  ADVISORY  WRITE PID 00:3a:1025820 0 EOF" (the
# device's numbers in hex, then the inode), a waiter's with "->" after the number. The device there is not trusted: on btrfs (whose
# subvolumes stat gives a device of their own) and on overlayfs, stat's device is not the one the table prints, and a held lock read
# as free (review of 2026-12-01). So a line is matched on the inode alone, and kept only when its process has the lock file open:
# `test -ef` stats both sides the same way, so the device's quirk cancels out, and the same inode on another file system is not taken
# for the lock. When that process's open files cannot be read (another user's, or a process gone: tools/showcase.sh's lock was taken
# by a flock that has ended), the line is kept only when its device is stat's too, as before. Fails when there is no table to read;
# prints nothing when the lock file is not there yet. VR_HEAVY_PROC_LOCKS reads another table, for a test.
lock_table() { # [LOCK FILE, default the lock: slot 1's]
    local file=${1:-$lock} dev inode key state pid match f
    [ -r "$proc_locks" ] || return 1
    read -r dev inode < <(stat -L -c '%d %i' "$file" 2>/dev/null) || return 0
    # The device number split into major and minor as the C library does (gnu_dev_major and gnu_dev_minor), so no newer stat is needed.
    key=$(printf '%02x:%02x:%s' $((((dev >> 8) & 0xfff) | ((dev >> 32) & ~0xfff))) $(((dev & 0xff) | ((dev >> 12) & ~0xff))) "$inode")
    while read -r state pid match; do
        if [ -r "/proc/$pid/fd" ]; then
            for f in "/proc/$pid/fd"/*; do
                if [ "$f" -ef "$file" ]; then
                    echo "$state $pid"
                    break
                fi
            done
        elif [ "$match" = key ]; then
            echo "$state $pid"
        fi
    done < <(awk -v inode="$inode" -v key="$key" '
        { for (i = 3; i <= NF; i++) if ($i ~ ("^[0-9a-f]+:[0-9a-f]+:" inode "$")) { print ($2 == "->" ? "waits" : "held"), $(i - 1), ($i == key ? "key" : "-"); break } }' "$proc_locks")
}

# The job log's awk parts. A job's kind is its command with the wrappers (VAR=value, env, nice, timeout N, bash -c, python3 -I),
# paths, filters and options taken off: the program's own name, the tasks of a Gradle run (up to three) and the mode word of the
# tools that take one (gametest.sh main, quick.sh start); a Gradle run's tasks end at a pipe, "&&", ";" or a redirection.
# "tools/heavy.sh ./gradlew build --tests '*Foo*'" is "gradlew build",
# "python3 tools/fault.py 'main X' F a b" is "fault.py". A line is a job's when its four first fields are numbers but for a status
# of "killed"; anything else in the file is passed over.
awk_kind='
function base(w) { sub(/.*\//, "", w); return w }
function kind(cmd,   w, n, i, p, out, k, seen, last) {
    n = split(cmd, w, " ")
    for (i = 1; i <= n; i++) {
        p = base(w[i])
        if (w[i] ~ /^[A-Za-z_][A-Za-z0-9_]*=/ || p ~ /^(env|nice|nohup|time|exec|command)$/) continue
        if (p == "timeout") { while (i + 1 <= n && w[i + 1] ~ /^-/) i++; i++; continue }
        if (p ~ /^((ba|da|z)?sh|python[0-9.]*)$/) { while (i + 1 <= n && w[i + 1] ~ /^-/) i++; continue }
        break
    }
    if (i > n) return "?"
    out = base(w[i])
    if (out == "gradlew") {
        for (i++; i <= n && k < 3; i++) {
            if (w[i] ~ /^[0-9]*[<>|&;]/) break
            if (w[i] ~ /[;|&]$/) { last = 1; sub(/[;|&]+$/, "", w[i]) }
            if (w[i] ~ /^(--tests|-x|--exclude-task|--max-workers|-p|--project-dir)$/) { i++; continue }
            if (w[i] ~ /^[A-Za-z][A-Za-z0-9:_-]*$/ && !(w[i] in seen)) { seen[w[i]] = 1; out = out " " w[i]; k++ }
            if (last) break
        }
    } else if (out ~ /^(gametest|gametest-warm|verify|quick|ci-local|showcase)\.sh$/ && i < n && w[i + 1] ~ /^[a-z][a-z0-9-]*$/ && length(w[i + 1]) <= 12) {
        out = out " " w[i + 1]
    }
    return out
}
function is_job() { return NF >= 6 && $1 ~ /^[0-9]+$/ && $2 ~ /^[0-9]+$/ && $3 ~ /^[0-9]+$/ && ($4 ~ /^[0-9]+$/ || $4 == "killed") }
function span(s) {
    if (s < 0) s = 0
    if (s < 60) return sprintf("%ds", s)
    if (s < 3600) return sprintf("%dm%02ds", int(s / 60), s % 60)
    if (s < 172800) return sprintf("%dh%02dm", int(s / 3600), int(s % 3600 / 60))
    return sprintf("%dd%02dh", int(s / 86400), int(s % 86400 / 3600))
}
'

# For each "KEY<tab>COMMAND" line on stdin, "KEY<tab>KIND<tab>MEDIAN<tab>RUNS": the median run time in seconds of the last 15 jobs of
# that kind in the log that were not killed (a failed one counts: failing is part of how long a kind takes), and how many that was.
# A kind with no past runs gets "-" and 0 (not an empty field: read joins the tabs round one).
kind_stats() {
    local log=$joblog
    [ -n "$log" ] && [ -r "$log" ] || log=/dev/null
    awk -F'\t' -v logf="$log" "$awk_kind"'
        FILENAME == logf { if (is_job() && $4 != "killed") { s = kind($6); runs[s, ++count[s]] = $3 - $2 }; next }
        {
            s = kind($2); n = count[s] + 0; m = 0
            for (i = (n > 15 ? n - 14 : 1); i <= n; i++) {
                v = runs[s, i]
                for (j = m; j > 0 && sorted[j] > v; j--) sorted[j + 1] = sorted[j]
                sorted[j + 1] = v; m++
            }
            median = m == 0 ? "-" : (m % 2 ? sorted[(m + 1) / 2] : int((sorted[m / 2] + sorted[m / 2 + 1]) / 2))
            printf "%s\t%s\t%s\t%d\n", $1, s, median, m
        }' "$log" -
}

# The guess's words for a time: "10:42 (in 3m10s)", or "now", the clock read with the shell's own printf.
at_time() { # seconds from now
    local when
    [ "$1" -gt 0 ] || { echo "now"; return; }
    printf -v when '%(%H:%M)T' "$(($(printf '%(%s)T' -1) + $1))"
    echo "$when (in $(span "$1"))"
}

# "(guess from 12 runs of 'verify.sh')" for a job in show_queue's tables.
guess_from() { echo "(guess from ${runs_of[$1]} run$([ "${runs_of[$1]}" = 1 ] || echo s) of '${kind_of[$1]}')"; }

# --queue's line for slot 2 (heavy-two-slots), shown when there are two slots or slot 2 is held: free, with the memory the gate asks for
# and what there is now, or held and by which job (the same job as slot 1 for a whole-machine job). Reads $holder and $holder2.
slot_two_line() {
    local child took avail
    if [ -z "$holder2" ]; then
        [ "$slots" -ge 2 ] || return 0
        avail=$(mem_kb)
        echo "slot 2: free ($lock2); a job runs beside another with $mem_gb GB or more available${avail:+, now $(gb "$avail") GB}"
    elif [ ! -d "/proc/$holder2" ]; then
        echo "slot 2: HELD ($lock2) by pid $holder2, a process this shell cannot see"
    elif [ -n "$holder" ] && [ "$(ps -o ppid= -p "$holder2" 2>/dev/null | tr -d ' ')" = "$holder" ]; then
        echo "slot 2: HELD ($lock2) by the same job, pid $holder (a whole-machine job takes both slots)"
    else
        child=$(pgrep -o -P "$holder2" 2>/dev/null)
        took=$(ran "${child:-$holder2}")
        echo "slot 2: HELD ($lock2) by pid $holder2 for $(span "${took:-0}"), $(job "$holder2")"
    fi
    [ "$slots" -ge 2 ] || echo "        (this machine has one slot now: no new job takes slot 2)"
    return 0
}

# tools/heavy.sh --queue. Read only: no ticket is made, none is dropped (oldest() drops, so it is not called), the lock is not taken.
# Whether job shell PID is still in the wait for the Android build below: an Android build runs, and the shell's child is that
# loop's "sleep 15" (n1201d-queue-android-wait).
android_wait() { # PID
    local p
    pgrep -f "[a]nvil/gradle/wrapper" >/dev/null || return 1
    for p in $(pgrep -P "$1" 2>/dev/null); do
        [ "$(tr '\0' ' ' < "/proc/$p/cmdline" 2>/dev/null)" = "sleep 15 " ] && return 0
    done
    return 1
}

show_queue() {
    local table holder child took now_ns t pid ns mtime why line tickets="" pids=" " n=0 live=0 dropped=0 loose=0 loose_lines=""
    local held_s=0 key k_kind k_med k_runs ahead=0 ahead2=0 start unsure=0 stats_in="" can_tell=1 table2 holder2 whole
    local -A kind_of=() med_of=() runs_of=()
    now_ns=$(date +%s%N)
    if ! table=$(lock_table); then
        echo "lock:   cannot tell, with no $proc_locks to read ($lock)"
        table=""
        can_tell=0
    fi
    holder=$(awk '$1 == "held" { print $2; exit }' <<< "$table")
    table2=$(lock_table "$lock2" 2>/dev/null) || table2=""
    holder2=$(awk '$1 == "held" { print $2; exit }' <<< "$table2")
    table+=${table2:+$'\n'$table2}
    tickets=$(ls "$queue" 2>/dev/null | sort)
    # The guesses: each job's kind and the median run of its kind in the job log, read in one pass for the holder and every ticket.
    [ -z "$holder" ] || [ ! -r "/proc/$holder/cmdline" ] || stats_in+="$holder"$'\t'"$(command_of "$holder")"$'\n'
    [ -z "$holder2" ] || [ ! -r "/proc/$holder2/cmdline" ] || stats_in+="$holder2"$'\t'"$(command_of "$holder2")"$'\n'
    for t in $tickets; do
        [ -r "/proc/${t##*-}/cmdline" ] && stats_in+="${t##*-}"$'\t'"$(command_of "${t##*-}")"$'\n'
    done
    if [ -n "$stats_in" ]; then
        while IFS=$'\t' read -r key k_kind k_med k_runs; do
            kind_of[$key]=$k_kind; med_of[$key]=${k_med#-}; runs_of[$key]=$k_runs
        done < <(printf '%s' "$stats_in" | kind_stats)
    fi
    if [ "$can_tell" = 1 ]; then
        if [ -z "$holder" ]; then
            echo "lock:   free ($lock$([ -e "$lock" ] || echo ', no lock file yet'))"
        elif [ ! -d "/proc/$holder" ]; then
            echo "lock:   HELD ($lock) by pid $holder, a process this shell cannot see"
            unsure=1
        else
            # A job of this script holds it through flock, whose child it started on taking the lock: that child's age is how long
            # it has held it. Any other holder (tools/showcase.sh's own shell) took it at some time in its life.
            child=$(pgrep -o -P "$holder" 2>/dev/null)
            if [ "$(cat "/proc/$holder/comm" 2>/dev/null)" = flock ] && [ -n "$child" ] && took=$(ran "$child") && [ -n "$took" ]; then
                held_s=$took
                took="for $(span "$took")"
            else
                took=$(ran "$holder")
                if [ -n "$took" ]; then took="(held for no longer than its process has run, $(span "$took"))"; else took="(for a time it cannot tell)"; fi
            fi
            echo "lock:   HELD ($lock) by pid $holder $took, $(job "$holder")"
            # Still in the wait for the Android build (n1201d-queue-android-wait): its shell's one child is that loop's "sleep 15",
            # not the command, so a long hold is not taken for a slow job.
            if [ -n "$child" ] && android_wait "$child"; then
                echo "        waiting for the Android build in the other session: its command has not started"
            fi
            # When it ends: its kind's median less the time it has held the lock, or now when it has run past that.
            if [ -n "${med_of[$holder]:-}" ]; then
                ahead=$((med_of[$holder] - held_s)); [ "$ahead" -ge 0 ] || ahead=0
                echo "        guess: ends about $(at_time "$ahead"), runs about $(span "${med_of[$holder]}") $(guess_from "$holder")"
            else
                echo "        guess: no past runs of '${kind_of[$holder]:-?}', so no guess when it ends"
                unsure=1
            fi
            # A long hold (n1213c-idea-heavy-long-hold): a 35-minute client sweep once kept a builder's small check waiting 70 minutes.
            if [ "$held_s" -ge "${VR_HEAVY_LONG_HOLD:-900}" ]; then
                echo "        long hold: past $(span "${VR_HEAVY_LONG_HOLD:-900}"); a small branch's compile and fastTest need not wait: tools/light.sh ./gradlew compileJava compileTestJava fastTest"
            fi
        fi
        slot_two_line
        # With two slots, slot 2 is free at its own holder's guessed end (heavy-queue-two-slots); a whole-machine job's is slot 1's.
        if [ "$slots" -ge 2 ] && [ -n "$holder2" ]; then
            if [ -n "$holder" ] && [ "$(ps -o ppid= -p "$holder2" 2>/dev/null | tr -d ' ')" = "$holder" ]; then
                ahead2=$ahead
            elif [ -n "${med_of[$holder2]:-}" ]; then
                child=$(pgrep -o -P "$holder2" 2>/dev/null)
                took=$(ran "${child:-$holder2}")
                ahead2=$((med_of[$holder2] - ${took:-0})); [ "$ahead2" -ge 0 ] || ahead2=0
            else
                unsure=1
            fi
        fi
    else
        # With no table the holder is unknown, so a waiting job's start is too.
        unsure=1
    fi

    for t in $tickets; do pids+="${t##*-} "; done
    # A process at the flock with no ticket: a caller that does not use this script, or a job that could not write one.
    for pid in $(awk '$1 == "waits" { print $2 }' <<< "$table"); do
        case "$pids" in *" $pid "*) continue ;; esac
        loose=$((loose + 1))
        loose_lines+="  -  pid $pid at the lock with no ticket, served in no set order, $(job "$pid")"$'\n'
    done
    if [ -z "$tickets" ] && [ "$loose" -eq 0 ]; then
        echo "queue:  no jobs waiting"
        return 0
    fi

    echo "queue:  oldest first ($queue)"
    for t in $tickets; do
        n=$((n + 1))
        pid=${t##*-}
        ns=${t%%-*}
        case "$ns" in '' | *[!0-9]*) line="asked at an unknown time" ;; *) line="asked $(span $(((now_ns - ns) / 1000000000))) ago" ;; esac
        mtime=$(stat -c %Y "$queue/$t" 2>/dev/null || echo "$((now_ns / 1000000000))")
        if ! alive "$t"; then
            dropped=$((dropped + 1))
            if kill -0 "$pid" 2>/dev/null; then why="pid $pid now runs $(cat "/proc/$pid/comm" 2>/dev/null), not a heavy job"; else why="no process $pid"; fi
            echo "  $n. DEAD   ($why), $line; left in place: the next job that waits drops it"
        elif [ $((now_ns / 1000000000 - mtime)) -gt $((ticket_max_minutes * 60)) ]; then
            dropped=$((dropped + 1))
            echo "  $n. STALE  pid $pid, older than $ticket_max_minutes minutes, $line; left in place: the next job that waits drops it"
        else
            live=$((live + 1))
            why=""
            grep -qx "waits $pid" <<< "$table" && why=", at the lock: next"
            echo "  $n. pid $pid waiting, $line$why, $(job "$pid")"
            # It starts when every job ahead has run its kind's median; a job ahead with no past runs makes that the earliest it can.
            # With two slots (heavy-queue-two-slots) it starts when the first slot is free, a whole-machine job when both are.
            whole=0
            if [ "$slots" -ge 2 ]; then
                if whole_in "$(command_of "$pid")" "$(readlink "/proc/$pid/cwd" 2>/dev/null)"; then whole=1; fi
                if [ "$whole" = 1 ]; then
                    [ "$ahead2" -le "$ahead" ] || ahead=$ahead2
                    ahead2=$ahead
                elif [ "$ahead2" -lt "$ahead" ]; then
                    # Slot 2 is free first: swap, so $ahead is always the slot this job takes.
                    start=$ahead; ahead=$ahead2; ahead2=$start
                fi
            fi
            if [ "$unsure" = 0 ]; then line="starts about $(at_time "$ahead")"; else line="starts no sooner than $(at_time "$ahead"), a job ahead having no past runs"; fi
            [ "$whole" = 0 ] || line+=", in both slots"
            if [ -n "${med_of[$pid]:-}" ]; then
                line+=", runs about $(span "${med_of[$pid]}") $(guess_from "$pid")"
                ahead=$((ahead + med_of[$pid]))
                [ "$whole" = 0 ] || ahead2=$ahead
            else
                line+=", no past runs of '${kind_of[$pid]:-?}'"
                unsure=1
            fi
            echo "      guess: $line"
        fi
    done
    printf '%s' "$loose_lines"
    case "$live" in 0) line="no jobs waiting" ;; 1) line="1 job waiting" ;; *) line="$live jobs waiting" ;; esac
    [ "$loose" -eq 0 ] || line+=", and $loose at the lock with no ticket"
    [ "$dropped" -eq 0 ] || line+="; $dropped dead or stale ticket(s) left in place"
    echo "total:  $line"
}

# tools/heavy.sh --log [--since YYYY-MM-DD]: the job log's totals, for a stretch's report and for planning around the waits. Read only.
show_log() { # [since, seconds since 1970]
    local since=${1:-0}
    if [ -z "$joblog" ] || [ ! -s "$joblog" ]; then
        echo "jobs:    none yet (${joblog:-no job log: VR_HEAVY_JOBLOG is empty})"
        return 0
    fi
    awk -F'\t' -v since="$since" -v home="$HOME" "$awk_kind"'
        function when(t) { return strftime("%Y-%m-%d %H:%M", t) }
        is_job() && $1 >= since {
            jobs++; w = $2 - $1; r = $3 - $2; if (w < 0) w = 0; if (r < 0) r = 0
            waited += w; run += r
            if ($4 == "0") ok++; else if ($4 == "killed") killed++; else failed++
            if (first == "" || $1 < first) first = $1
            if ($3 > last) last = $3
            dir = $5; if (index(dir, home "/") == 1) dir = "~" substr(dir, length(home) + 1)
            cmd = $6; if (length(cmd) > 70) cmd = substr(cmd, 1, 67) "..."
            waits[jobs] = w; about[jobs] = "asked " when($1) ", in " dir ": " cmd
            k = kind($6); kind_run[k] += r; kind_jobs[k]++
        }
        $1 == "memory-hold" && $2 ~ /^[0-9]+$/ && $2 >= since { holds++; if (low == "" || $3 < low) low = $3; budget = $4 }
        END {
            if (jobs == 0) { print "jobs:    none" (since > 0 ? " since " when(since) : "") " in the log"; exit }
            printf "jobs:    %d from %s to %s: %d passed, %d failed, %d killed\n", jobs, when(first), when(last), ok, failed, killed
            printf "run:     %.1f minutes\n", run / 60
            printf "waited:  %.1f minutes, %s a job on average\n", waited / 60, span(int(waited / jobs))
            print "longest waits:"
            for (n = 1; n <= 5 && n <= jobs; n++) {
                best = 0
                for (i = 1; i <= jobs; i++) if (!(i in shown) && (best == 0 || waits[i] > waits[best])) best = i
                if (waits[best] == 0) { if (n == 1) print "  none: every job got the lock as it asked"; break }
                shown[best] = 1
                printf "  %7s  %s\n", span(waits[best]), about[best]
            }
            print "kinds, most time run first:"
            for (n = 1; n <= 8; n++) {
                best = ""
                for (k in kind_run) if (!(k in listed) && (best == "" || kind_run[k] > kind_run[best])) best = k
                if (best == "") break
                listed[best] = 1
                printf "  %-28s %6.1f minutes in %d job%s\n", best, kind_run[best] / 60, kind_jobs[best], kind_jobs[best] == 1 ? "" : "s"
            }
            if (holds) printf "memory holds: %d (a job kept from a free slot beside another), MemAvailable as low as %.1f GB, budget %.1f GB\n", holds, low / 1024, budget / 1024
        }' "$joblog"
}

# tools/heavy.sh --wait TARGET [SECONDS]. Read only: no ticket is made or dropped (oldest() drops, so it is not called), the lock is
# not taken, nothing is killed.
live_tickets() { # the tickets of live jobs, oldest first; a dead one is left for a waiting job to drop
    local t
    for t in $(ls "$queue" 2>/dev/null | sort); do alive "$t" && echo "$t"; done
    return 0
}

family() { # PID: the process and its descendants
    local p
    echo "$1"
    for p in $(pgrep -P "$1" 2>/dev/null); do family "$p"; done
}

writers() { # FILE: the processes whose output (fd 1 or 2) goes to FILE, compared as strings, so a name with [, * or ? is no glob
    local l pid
    for l in /proc/[0-9]*/fd/1 /proc/[0-9]*/fd/2; do
        [ "$(readlink "$l" 2>/dev/null)" = "$1" ] || continue
        pid=${l#/proc/}; echo "${pid%%/*}"
    done | sort -un
}

is_heavy() { # PID: this script itself (bash heavy.sh, or heavy.sh run by its path) or the flock it became, not a shell that runs it
    local args=()
    [ "$(cat "/proc/$1/comm" 2>/dev/null)" = flock ] && return 0
    mapfile -d '' -t args 2>/dev/null < "/proc/$1/cmdline"
    case "${args[0]:-}" in heavy.sh | */heavy.sh) return 0 ;; esac
    case "${args[1]:-}" in heavy.sh | */heavy.sh) return 0 ;; esac
    return 1
}

# Sets wstate (queued, running, done or none) and wline (the words), for the job named by $wtarget ($wkind: file or pid).
wait_state() {
    local c cands t pid table holder holder2 tickets live=0 rank=0 n=0 found="" took child ahead="" shown=0 more=0 rec st ended out f guess
    wstate="" wline="" wout=""
    if [ "$wkind" = pid ]; then
        cands=$(family "$wtarget")
    else
        cands=$(writers "$wreal")
    fi
    table=$(lock_table 2>/dev/null) || table=""
    holder=$(awk '$1 == "held" { print $2; exit }' <<< "$table")
    holder2=$(lock_table "$lock2" 2>/dev/null | awk '$1 == "held" { print $2; exit }')
    tickets=$(live_tickets)
    for t in $tickets; do live=$((live + 1)); done
    # The job is the one of the candidates with a ticket (queued) or the lock (running).
    for c in $cands; do
        n=0
        for t in $tickets; do
            n=$((n + 1))
            if [ "${t##*-}" = "$c" ]; then found=$c; rank=$n; break; fi
        done
        [ -n "$found" ] && break
    done
    if [ -n "$found" ]; then
        wstate=queued
        [ -z "$holder" ] || [ "$holder" = "$found" ] || { ahead="the lock is held by pid $holder$(named "$holder")"; shown=1; }
        # Slot 2's holder, unless it is slot 1's own whole-machine job.
        if [ -n "$holder2" ] && [ "$(ps -o ppid= -p "$holder2" 2>/dev/null | tr -d ' ')" != "$holder" ]; then
            ahead+="${ahead:+; }slot 2 is held by pid $holder2$(named "$holder2")"; shown=$((shown + 1))
        fi
        n=0
        for t in $tickets; do
            n=$((n + 1))
            [ "$n" -lt "$rank" ] || break
            if [ "$shown" -lt 3 ]; then
                ahead+="${ahead:+; }pid ${t##*-}$(named "${t##*-}")"
                shown=$((shown + 1))
            else
                more=$((more + 1))
            fi
        done
        [ "$more" -eq 0 ] || ahead+=" and $more more"
        wline="queued, position $rank of $live (ahead: ${ahead:-nothing})"
        # When it starts, as --queue guesses it for this ticket (n1218k-idea-heavy-eta: an agent waited 25 minutes at place 2 not knowing),
        # read from --queue's own lines in a subshell, so its variables never touch these.
        guess=$(show_queue 2>/dev/null | awk -v p="pid $found waiting" 'seen && /^      guess: / { sub(/^      guess: /, ""); print; exit } index($0, p) { seen = 1 }')
        [ -z "$guess" ] || wline+="; $guess"
        return 0
    fi
    for c in $cands; do
        if [ -n "$holder" ] && [ "$c" = "$holder" ]; then found=$c; break; fi
        if [ -n "$holder2" ] && [ "$c" = "$holder2" ]; then found=$c; break; fi
    done
    if [ -n "$found" ]; then
        wstate=running
        child=$(pgrep -o -P "$found" 2>/dev/null)
        took=$(ran "${child:-$found}")
        wline="running for $(span "${took:-0}")$(named "$found")"
        [ "$found" != "$holder2" ] || wline+=" [slot 2]"
        return 0
    fi
    # A live process of this script with no ticket and not at the lock: one that could make no ticket, or one in the moment between.
    for c in $cands; do
        if [ ! -e "$donedir/$c" ] && kill -0 "$c" 2>/dev/null && is_heavy "$c"; then
            wstate=queued
            wline="queued, position unknown (pid $c has no ticket${holder:+; the lock is held by pid $holder$(named "$holder")})"
            return 0
        fi
    done
    # Any other live process still writing to the file, or of the process named: a script that runs heavy.sh more than once, or does
    # light work before or after it (review of 2026-12-03). It is not done while it runs, whatever an earlier inner job's record says.
    for c in $cands; do
        kill -0 "$c" 2>/dev/null || continue
        wstate=running
        wline="running, not at the heavy lock: pid $c$(named "$c")"
        return 0
    done
    # Gone, or never was: its record, by process id or by the output file it wrote to.
    rec=""
    if [ "$wkind" = pid ]; then
        [ -f "$donedir/$wtarget" ] && rec="$donedir/$wtarget"
    else
        for f in $(ls -t "$donedir" 2>/dev/null); do
            if [ "$(cut -f3 "$donedir/$f" 2>/dev/null)" = "$wreal" ]; then rec="$donedir/$f"; break; fi
        done
    fi
    if [ -n "$rec" ]; then
        IFS=$'\t' read -r st ended out < "$rec"
        # A record older than the log's last write belongs to an earlier job that used the same file.
        if [ "$wkind" = file ] && [ "$((ended + 60))" -lt "$(stat -c %Y "$wreal" 2>/dev/null || echo 0)" ]; then
            rec=""
        else
            wstate=done
            wout=${out:-}
            wline="done: exit $st"
            return 0
        fi
    fi
    if [ "$wkind" = file ] && [ -n "$wasseen" ]; then
        wstate=done
        wline="done: exit unknown (the job is gone and left no record: killed while it queued, or with SIGKILL)"
        wout=$wreal
        return 0
    fi
    wstate=none
    if [ "$wkind" = pid ]; then wline="none: no heavy job with process id $wtarget runs now, and none ended with it"
    else wline="none: no heavy job has $wtarget as its output now, and none ended writing to it"; fi
    return 0
}

wait_job() { # TARGET [SECONDS]
    local limit=${2:-240} asked=${2:-240} deadline rem
    [ $# -ge 1 ] && [ $# -le 2 ] || usage
    case "$limit" in '' | *[!0-9]*) echo "heavy.sh: --wait takes a number of seconds, not $limit" >&2; usage ;; esac
    # More than three digits is over 270 whatever it says (a 20-digit number would overflow the test and leave the wait unbounded);
    # 10# reads 08 and 09 as decimal, not as bad octal (review of 2026-12-03).
    case "$limit" in ????*) limit=271 ;; *) limit=$((10#$limit)) ;; esac
    if [ "$limit" -gt 270 ]; then
        echo "heavy.sh: --wait waits at most 270 seconds (an agent's prompt cache lasts 5 minutes), not $asked; ask again after it returns" >&2
        exit 2
    fi
    wtarget=$1 wasseen="" wreal="" wout=""
    donedir="$lock.done"
    case "$wtarget" in
        '' | *[!0-9]* | */*) wkind=file ;;
        *) [ -f "$wtarget" ] && wkind=file || wkind=pid ;;
    esac
    case "$wkind" in
        file)
            wreal=$(readlink -f "$wtarget" 2>/dev/null)
            [ -f "$wreal" ] || { echo "heavy.sh: --wait: no such file: $wtarget" >&2; exit 2; } ;;
    esac
    deadline=$((SECONDS + limit))
    while :; do
        wait_state
        case "$wstate" in queued | running) wasseen=1 ;; done | none) break ;; esac
        rem=$((deadline - SECONDS))
        [ "$rem" -gt 0 ] || break
        sleep $((rem < 3 ? rem : 3))
    done
    echo "$wline"
    if [ "$wstate" = done ] && [ -f "$wout" ]; then
        tail -n 8 "$wout" 2>/dev/null | cut -c1-300 | sed 's/^/    /'
    fi
    [ "$wstate" != none ] || exit 3
    exit 0
}

# The options are handled before anything else, so they never make a ticket or wait; anything else is the command to run. A first
# word starting with "-" is never a command: --help once joined the queue and ran "--help" as a job (2026-12-01).
chain_text="" # the job log's command for a --chain, set below
case "${1:-}" in
    --queue)
        [ $# -eq 1 ] || usage
        show_queue
        exit 0 ;;
    --log)
        since=0
        if [ $# -gt 1 ]; then
            [ $# -eq 3 ] && [ "$2" = --since ] || usage
            [[ "$3" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] && since=$(date -d "$3" +%s 2>/dev/null) || { echo "heavy.sh: --since takes a date as YYYY-MM-DD, not $3" >&2; usage; }
        fi
        show_log "$since"
        exit 0 ;;
    --wait)
        shift
        wait_job "$@" ;;
    --checks)
        # A branch's checks in one hold (n1213a-idea-heavy-batch-verify): written as a batch, then run as --batch runs one.
        [ $# -le 2 ] || { echo "heavy.sh: --checks takes at most one faults file" >&2; usage; }
        [ -f tools/verify.sh ] || { echo "heavy.sh: --checks runs at a checkout's top, where tools/verify.sh is; not in $PWD" >&2; exit 2; }
        if [ $# -eq 2 ] && { [ ! -f "$2" ] || [ ! -r "$2" ]; }; then echo "heavy.sh: --checks cannot read the faults file '$2'" >&2; exit 2; fi
        # The known-issues list first, before a ticket (n1214h-idea-heavy-known-issues): a stale list fails verify only after the
        # faults have run, and the second verify cost about 6 minutes more. It takes a second here, with no wait in the queue.
        if [ -f tools/known_issues.py ] && ! python3 tools/known_issues.py --check >&2; then
            echo "heavy.sh: --checks found docs/known-issues.md out of step with docs/known-issues/: run python3 tools/known_issues.py, commit, and run it again" >&2
            exit 2
        fi
        mkdir -p build
        checks_file=$PWD/build/heavy-checks.batch
        light_step=(./gradlew compileTestJava fastTest -q)
        {
            echo "# tools/heavy.sh --checks: the fault checks, then tools/verify.sh, in one hold (compile and fastTest ran in the light lane)"
            if [ $# -eq 2 ]; then printf 'tools/fault.py --file %q\n' "$(cd "$(dirname "$2")" && pwd)/$(basename "$2")"; fi
            echo "tools/verify.sh"
        } > "$checks_file"
        if [ -n "${VR_CHECKS_PRINT:-}" ]; then echo "light: ${light_step[*]}"; grep -v '^#' "$checks_file"; exit 0; fi
        batch_runner=$(dirname "$0")/heavy-batch.sh
        bash "$batch_runner" --check "$checks_file" >/dev/null || exit 2
        # Compile and fastTest in the light lane first (n1215l-idea-checks-light-first): a branch waited behind three ships before its
        # compile ran in the hold; a failure here now shows about 20 minutes sooner and takes no place in the queue.
        echo "heavy.sh: --checks runs ${light_step[*]} in the light lane first" >&2
        bash "$(dirname "$0")/light.sh" "${light_step[@]}"; light_status=$?
        if [ "$light_status" -ne 0 ]; then
            echo "heavy.sh: --checks: compile or fastTest failed in the light lane (status $light_status); nothing was queued" >&2
            exit "$light_status"
        fi
        set -- bash "$(cd "$(dirname "$batch_runner")" && pwd)/heavy-batch.sh" "$checks_file" ;;
    --batch)
        # Steps in one hold (n1209e-idea-heavy-batch): tools/heavy-batch.sh runs them, checked first so a bad file takes no ticket. The
        # batch takes the whole machine when any step would (a client look, a restart test), read from the file's text and its steps' scripts.
        [ $# -eq 2 ] || { echo "heavy.sh: --batch takes one file of steps" >&2; usage; }
        batch_runner=$(dirname "$0")/heavy-batch.sh
        bash "$batch_runner" --check "$2" >/dev/null || exit 2
        if [ "$slots" -ge 2 ] && whole_in "$(< "$2")"; then export VR_HEAVY_WHOLE=1; fi
        set -- bash "$(cd "$(dirname "$batch_runner")" && pwd)/heavy-batch.sh" "$(cd "$(dirname "$2")" && pwd)/$(basename "$2")" ;;
    --chain)
        # Steps given on the line, under one ticket (n1130y-heavy-chain): written as a batch file, then run as --batch runs one.
        shift
        [ $# -gt 0 ] || { echo "heavy.sh: --chain takes one or more steps, a shell command each in one argument" >&2; usage; }
        chain_text=""
        for step in "$@"; do
            trimmed=${step#"${step%%[![:space:]]*}"}
            case "$step" in *$'\n'* | *$'\r'*) echo "heavy.sh: --chain: a step holds a line break; give each step as one line: $step" >&2; exit 2 ;; esac
            case "$trimmed" in
                '') echo "heavy.sh: --chain: a step is empty" >&2; exit 2 ;;
                '#'*) echo "heavy.sh: --chain: a step starts with '#', which a batch skips: $step" >&2; exit 2 ;;
            esac
            chain_text+="${chain_text:+ && }$trimmed"
        done
        chain_dir="$lock.chains"
        mkdir -p "$chain_dir" || { echo "heavy.sh: --chain cannot make $chain_dir" >&2; exit 2; }
        find "$chain_dir" -maxdepth 1 -type f -name '*.batch' -mmin +2880 -delete 2>/dev/null
        chain_file="$chain_dir/$$.batch"
        printf '%s\n' "$@" > "$chain_file" || { echo "heavy.sh: --chain cannot write $chain_file" >&2; exit 2; }
        batch_runner=$(dirname "$0")/heavy-batch.sh
        bash "$batch_runner" --check "$chain_file" >/dev/null || exit 2
        if [ "$slots" -ge 2 ] && whole_in "$(< "$chain_file")"; then export VR_HEAVY_WHOLE=1; fi
        chain_text="heavy-batch.sh chain: $chain_text"
        set -- bash "$(cd "$(dirname "$batch_runner")" && pwd)/heavy-batch.sh" "$chain_file" ;;
    -h | --help) usage 0 ;;
    -*) echo "heavy.sh: unknown option $1" >&2; usage ;;
esac
[ $# -gt 0 ] || usage

# A GameTest run whose tests changed checks their spots apart first, in the light lane, and joins no queue when two clash
# (n1205d-idea-fault-spots-first): tools/spots-first.sh says when it checks and how to skip it.
if [ -x tools/spots-first.sh ]; then
    tools/spots-first.sh "$@" || exit 1
fi

# A ship whose branch builds an approved idea with no "Closes: ID" line in its note is refused before it takes a ticket
# (n1216b-idea-ship-closes-refuse): tools/ship.sh refuses it too, but only once it holds the lock, after the wait in the queue.
for arg in "$@"; do
    case "$arg" in
        tools/ship.sh | */tools/ship.sh)
            closes_top=$(cd "$(dirname "$arg")/.." 2>/dev/null && pwd) || break
            if [ -f "$closes_top/tools/closes_check.py" ] && ! (cd "$closes_top" && python3 tools/closes_check.py); then
                echo "heavy.sh: the ship was refused before the queue (above); nothing was queued" >&2
                exit 1
            fi
            # A ship that will run the look check (tools/look_guard.py due; n1216b-idea-look-guard) starts the client in its hold, so it
            # takes the whole machine, as look-regress.sh run alone does.
            if [ "${SHIP_LOOKS:-}" != skip ] && [ -f "$closes_top/tools/look_guard.py" ] \
                && (cd "$closes_top" && python3 -B tools/look_guard.py due origin/main >/dev/null 2>&1); then
                echo "heavy.sh: this ship touches client rendering or assets: it runs the look check and takes the whole machine" >&2
                export VR_HEAVY_WHOLE=1
            fi
            break ;;
    esac
done

# A ship, or a landing script that calls one, whose notes the fold would refuse is refused here too (n1226z-i-fold-check-first): tools/ship.sh
# reads them with the same --check, but only once it holds the lock.
for arg in "$@"; do
    notes_top=""
    case "$arg" in
        tools/ship.sh | */tools/ship.sh) notes_top=$(cd "$(dirname "$arg")/.." 2>/dev/null && pwd) ;;
        *.sh) [ -f "$arg" ] && grep -qE '^[^#]*tools/ship\.sh' "$arg" && notes_top=$(git rev-parse --show-toplevel 2>/dev/null) ;;
    esac
    [ -n "$notes_top" ] || continue
    if [ -f "$notes_top/tools/progress_fold.py" ] && ! (
        cd "$notes_top" && base=$(git merge-base origin/main HEAD 2>/dev/null) || exit 0
        notes=$({ git diff --name-only --diff-filter=AM "$base" -- 'docs/progress/*.md'
            git ls-files --others --exclude-standard -- 'docs/progress/*.md'; } | grep -v '/README\.md$')
        # shellcheck disable=SC2086 # one word a note
        [ -z "$notes" ] || python3 -B tools/progress_fold.py --check $notes >&2
    ); then
        echo "heavy.sh: the fold would refuse this branch's note (above; docs/progress/README.md); nothing was queued" >&2
        exit 1
    fi
    break
done

# A ship, or a landing script that calls one, first runs the unit tests fastTest leaves out (./gradlew slowUnitTest, about a minute in the
# light lane), when its branch changes src or build.gradle: one that fails joins no queue (q-hrvh1, 2026-12-25). A landing script is run
# from its branch's checkout. VR_SLOW_TESTS=skip leaves it out.
if [ -z "${VR_HEAVY_HELD:-}" ] && [ "${VR_SLOW_TESTS:-}" != skip ]; then
    for arg in "$@"; do
        slow_top=""
        case "$arg" in
            tools/ship.sh | */tools/ship.sh) slow_top=$(cd "$(dirname "$arg")/.." 2>/dev/null && pwd) ;;
            *.sh) [ -f "$arg" ] && grep -qE '^[^#]*tools/ship\.sh' "$arg" && slow_top=$(git rev-parse --show-toplevel 2>/dev/null) ;;
        esac
        [ -n "$slow_top" ] || continue
        if grep -qs "'slowUnitTest'" "$slow_top/build.gradle" && [ -x "$slow_top/tools/light.sh" ] \
            && [ -n "$(cd "$slow_top" && { git diff --name-only origin/main...HEAD; git diff --name-only HEAD; } 2>/dev/null | grep -E '^(src/|build\.gradle$)')" ] \
            && ! (cd "$slow_top" && tools/light.sh ./gradlew slowUnitTest -q >&2); then
            echo "heavy.sh: a unit test that fastTest leaves out failed (above); nothing was queued" >&2
            exit 1
        fi
        break
    done
fi

# The job log's line is made here but for the times the job gets the lock and ends, and its status, which the shell under the lock
# adds (below).
printf -v asked '%(%s)T' -1
jobtext="${chain_text:-$*}"
jobtext=${jobtext//[$'\n\t\r']/ }
jobtext="${PWD//[$'\n\t\r']/ }"$'\t'"${jobtext:0:200}"

ticket=""
if mkdir -p "$queue" 2>/dev/null; then
    ticket="$queue/$(date +%s%N)-$$"
    if : > "$ticket" 2>/dev/null; then
        trap 'rm -f "$ticket"' EXIT
        trap 'rm -f "$ticket"; exit 143' TERM
        trap 'rm -f "$ticket"; exit 130' INT HUP
    else
        ticket=""
    fi
fi

# Prune the Gradle daemon's own logs older than 7 days (the owner's answer n1201a-k-debug-console: they filled 17 GB by 2026-11-30;
# nothing else removes them). VR_HEAVY_DAEMON_LOGS moves the folder, for a test; an empty value skips it. Never fails the job.
daemon_logs=${VR_HEAVY_DAEMON_LOGS-${GRADLE_USER_HOME:-$HOME/.gradle}/daemon}
if [ -n "$daemon_logs" ] && [ -d "$daemon_logs" ]; then
    find "$daemon_logs" -mindepth 2 -maxdepth 2 -type f -name 'daemon-*.out.log' -mtime +7 -delete 2>/dev/null || true
fi

# Say so when another job holds the lock, so a wait is not taken for a hang (the check and the wait can race; it only words). The
# holder is named as --queue names it (n1201d-wait-line-names-job), read from the table of locks, never by taking the lock; when
# the table cannot say, the line names no one, as before.
whole=0
[ "$slots" -lt 2 ] || ! whole_machine "$@" || whole=1
if ! flock -n "$lock" true 2>/dev/null && { [ "$slots" -lt 2 ] || ! flock -n "$lock2" true 2>/dev/null; }; then
    holder=$(lock_table 2>/dev/null | awk '$1 == "held" { print $2; exit }')
    echo "heavy.sh: waiting for another heavy job to finish${holder:+: pid $holder$(named "$holder")}" >&2
elif [ -n "$ticket" ] && [ "$(oldest)" != "${ticket##*/}" ]; then
    echo "heavy.sh: waiting for the jobs that asked first" >&2
fi

if [ -n "$ticket" ]; then
    told=""
    while :; do
        first=$(oldest)
        # Our own ticket, or none (the queue emptied under us): our turn to go to the lock.
        if [ -z "$first" ] || [ "$first" = "${ticket##*/}" ]; then
            break
        fi
        if [ "$told" != "$first" ]; then
            told=$first
            # The job ahead by its process id, folder and command, as --queue names it, not by its raw ticket (n1201d-wait-line-names-job).
            echo "heavy.sh: $(ls "$queue" | sort | grep -n -F "${ticket##*/}" | cut -d: -f1) in the queue, behind pid ${first##*-}$(named "${first##*-}")" >&2
        fi
        sleep 1
    done
fi

# With two slots (heavy-two-slots), the job at the head of the queue takes a free slot, slot 1 first, keeping its ticket until it has
# one, so no job behind it passes it. A job that would run beside another (the other slot held) goes only when MemAvailable is at
# least the budget, read again every 2 seconds while it waits; each hold is one line in the job log ("memory-hold", the time, the
# MB available and the MB of the budget, the folder and the command; --log counts them) and one on stderr. A whole-machine job
# waits until both slots are free and takes both. With one slot none of this runs: the job goes to slot 1's flock as it always did.
locker=(flock -o "$lock")
if [ "$slots" -ge 2 ]; then
    told="" holding=0 budget_kb=$((mem_gb * 1048576))
    while :; do
        free1=0 free2=0
        flock -n "$lock" true 2>/dev/null && free1=1
        flock -n "$lock2" true 2>/dev/null && free2=1
        if [ "$whole" = 1 ]; then
            [ "$free1$free2" != 11 ] || { locker=(flock -o "$lock" flock -o "$lock2"); break; }
            [ "$told" = whole ] || { told=whole; echo "heavy.sh: next in the queue, waiting for both slots (a whole-machine job)" >&2; }
        elif [ "$free1$free2" = 11 ]; then
            break
        elif [ "$free1$free2" = 00 ]; then
            holding=0
            [ "$told" = both ] || { told=both; echo "heavy.sh: next in the queue, waiting for a slot (both are held)" >&2; }
        else
            avail=$(mem_kb)
            if [ -z "$avail" ] || [ "$avail" -ge "$budget_kb" ]; then
                [ "$free1" = 1 ] || locker=(flock -o "$lock2")
                break
            fi
            if [ "$holding" = 0 ]; then
                holding=1 told=hold
                echo "heavy.sh: next in the queue, slot $([ "$free1" = 1 ] && echo 1 || echo 2) is free but held back: MemAvailable $(gb "$avail") GB is under the budget of $mem_gb GB beside the other job" >&2
                [ -z "$joblog" ] || printf 'memory-hold\t%(%s)T\t%s\t%s\t%s\n' -1 "$((avail / 1024))" "$((mem_gb * 1024))" "$jobtext" >> "$joblog" 2>/dev/null
            fi
        fi
        sleep 2
    done
fi

# The ticket goes as the lock is taken (inside the flock), so the job behind us is next in line while we run; exec replaces this shell,
# so the traps above cannot do it. VR_HEAVY_TICKET is not given on to the command, nor are the job log's VR_HEAVY__ parts.
# The shell under the lock writes the job's line as it ends (its EXIT trap), killed or not: one printf appended, under the lock, so
# no other job's line can come between, then the log is cut to its last lines when it has grown past them. A TERM, INT or HUP that
# reaches this shell is acted on once the command has ended (bash runs a trap only between commands), and logged as "killed".
# "Got the lock" is taken after the wait for the Android build below, so that wait counts as waited, not as run time (the job cannot
# run yet); a job killed in that wait logs it all as waited, with no run time.
VR_HEAVY_TICKET="$ticket" VR_HEAVY__ASKED="$asked" VR_HEAVY__JOBTEXT="$jobtext" VR_HEAVY__JOBLOG="$joblog" VR_HEAVY__PID=$$ \
    VR_HEAVY__JOBLOG_LINES="$joblog_lines" VR_HEAVY__DONE="${joblog:+$lock.done}" exec "${locker[@]}" bash -c '
    [ -z "${VR_HEAVY_TICKET:-}" ] || rm -f "$VR_HEAVY_TICKET"
    got=""
    asked=$VR_HEAVY__ASKED jobtext=$VR_HEAVY__JOBTEXT joblog=$VR_HEAVY__JOBLOG keep=$VR_HEAVY__JOBLOG_LINES status=killed
    donedir=$VR_HEAVY__DONE heavypid=$VR_HEAVY__PID outpath=$(readlink -f "/proc/$$/fd/1" 2>/dev/null)
    [ -f "$outpath" ] || outpath=""
    unset VR_HEAVY_TICKET VR_HEAVY__ASKED VR_HEAVY__JOBTEXT VR_HEAVY__JOBLOG VR_HEAVY__JOBLOG_LINES VR_HEAVY__DONE VR_HEAVY__PID
    logline() {
        local ended lines
        printf -v ended "%(%s)T" -1
        printf "%s\t%s\t%s\t%s\t%s\n" "$asked" "${got:-$ended}" "$ended" "$status" "$jobtext" >> "$joblog" 2>/dev/null || return 0
        lines=$(wc -l < "$joblog" 2>/dev/null) || return 0
        if [ "$lines" -gt "$keep" ]; then
            tail -n "$keep" "$joblog" > "$joblog.cut.$$" 2>/dev/null && mv -f "$joblog.cut.$$" "$joblog" 2>/dev/null
            rm -f "$joblog.cut.$$" 2>/dev/null
        fi
        return 0
    }
    # What --wait reads once this job is gone: its status and end time, and the file its output went to, in "$lock.done/PID" (PID: that of
    # heavy.sh, whose place the first flock took; this shell is its child, or with both slots its grandchild). Written whole and moved
    # into place; the old ones go with it.
    record() {
        local ended
        [ -n "$donedir" ] || return 0
        printf -v ended "%(%s)T" -1
        mkdir -p "$donedir" 2>/dev/null || return 0
        printf "%s\t%s\t%s\n" "$status" "$ended" "$outpath" > "$donedir/$heavypid.$$" 2>/dev/null && mv -f "$donedir/$heavypid.$$" "$donedir/$heavypid" 2>/dev/null
        rm -f "$donedir/$heavypid.$$" 2>/dev/null
        find "$donedir" -maxdepth 1 -type f -mmin +2880 -delete 2>/dev/null
        return 0
    }
    finish() { logline; record; }
    if [ -n "$joblog" ]; then
        trap finish EXIT
        trap "exit 143" TERM
        trap "exit 130" INT
        trap "exit 129" HUP
    fi
    while pgrep -f "[a]nvil/gradle/wrapper" >/dev/null; do
        echo "heavy.sh: waiting for the Android build" >&2
        sleep 15
    done
    printf -v got "%(%s)T" -1
    VR_HEAVY_HELD=1 "$@"
    status=$?
    exit "$status"' heavy "$@"

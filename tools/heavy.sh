#!/usr/bin/env bash
# Runs one heavy job at a time on this machine, across every checkout, worktree and session: a Gradle build, a GameTest run, the
# client, tools/verify.sh, tools/land.sh or tools/ci-local.sh. Two side by side ran the machine out of memory on 2026-11-02
# (docs/machine.md). It also waits for the Android build in the other session, which doesn't take this lock.
#
#   tools/heavy.sh tools/verify.sh
#   tools/heavy.sh ./gradlew compileJava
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
# command and how long it has held it), then each ticket oldest first with its age, process id, folder and command, a dead one marked
# and left where it is, then a count. It reads the lock's holder from the kernel's table of locks (/proc/locks), so it never takes the
# lock, not even for a moment, and it makes no ticket and drops none; it is handled before anything else, and exits 0.
#
#   tools/heavy.sh -h | --help
#
# prints the usage and exits 0, with no ticket; any other first word starting with "-" is refused (status 2), also with no ticket.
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
# reads the log: how many jobs, the minutes they ran and waited, the longest waits and the kinds of job that ran longest. --queue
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
usage() { # [status]: 2 (the default) prints to stderr, 0 (asked for with -h or --help) to stdout
    local status=${1:-2}
    {
        echo "usage: tools/heavy.sh COMMAND [ARGS...]   runs COMMAND as the one heavy job on this machine"
        echo "       tools/heavy.sh --queue             shows the lock's holder and the queue, without joining it"
        echo "       tools/heavy.sh --log [--since YYYY-MM-DD]   totals from the job log: jobs, minutes run and waited, longest waits"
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
lock_table() {
    local dev inode key state pid match f
    [ -r "$proc_locks" ] || return 1
    read -r dev inode < <(stat -L -c '%d %i' "$lock" 2>/dev/null) || return 0
    # The device number split into major and minor as the C library does (gnu_dev_major and gnu_dev_minor), so no newer stat is needed.
    key=$(printf '%02x:%02x:%s' $((((dev >> 8) & 0xfff) | ((dev >> 32) & ~0xfff))) $(((dev & 0xff) | ((dev >> 12) & ~0xff))) "$inode")
    while read -r state pid match; do
        if [ -r "/proc/$pid/fd" ]; then
            for f in "/proc/$pid/fd"/*; do
                if [ "$f" -ef "$lock" ]; then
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

# tools/heavy.sh --queue. Read only: no ticket is made, none is dropped (oldest() drops, so it is not called), the lock is not taken.
show_queue() {
    local table holder child took now_ns t pid ns mtime why line tickets="" pids=" " n=0 live=0 dropped=0 loose=0 loose_lines=""
    local held_s=0 key k_kind k_med k_runs ahead=0 unsure=0 stats_in="" can_tell=1
    local -A kind_of=() med_of=() runs_of=()
    now_ns=$(date +%s%N)
    if ! table=$(lock_table); then
        echo "lock:   cannot tell, with no $proc_locks to read ($lock)"
        table=""
        can_tell=0
    fi
    holder=$(awk '$1 == "held" { print $2; exit }' <<< "$table")
    tickets=$(ls "$queue" 2>/dev/null | sort)
    # The guesses: each job's kind and the median run of its kind in the job log, read in one pass for the holder and every ticket.
    [ -z "$holder" ] || [ ! -r "/proc/$holder/cmdline" ] || stats_in+="$holder"$'\t'"$(command_of "$holder")"$'\n'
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
            # When it ends: its kind's median less the time it has held the lock, or now when it has run past that.
            if [ -n "${med_of[$holder]:-}" ]; then
                ahead=$((med_of[$holder] - held_s)); [ "$ahead" -ge 0 ] || ahead=0
                echo "        guess: ends about $(at_time "$ahead"), runs about $(span "${med_of[$holder]}") $(guess_from "$holder")"
            else
                echo "        guess: no past runs of '${kind_of[$holder]:-?}', so no guess when it ends"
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
            if [ "$unsure" = 0 ]; then line="starts about $(at_time "$ahead")"; else line="starts no sooner than $(at_time "$ahead"), a job ahead having no past runs"; fi
            if [ -n "${med_of[$pid]:-}" ]; then
                line+=", runs about $(span "${med_of[$pid]}") $(guess_from "$pid")"
                ahead=$((ahead + med_of[$pid]))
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
        }' "$joblog"
}

# The options are handled before anything else, so they never make a ticket or wait; anything else is the command to run. A first
# word starting with "-" is never a command: --help once joined the queue and ran "--help" as a job (2026-12-01).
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
    -h | --help) usage 0 ;;
    -*) echo "heavy.sh: unknown option $1" >&2; usage ;;
esac
[ $# -gt 0 ] || usage

# The job log's line is made here but for the times the job gets the lock and ends, and its status, which the shell under the lock
# adds (below).
printf -v asked '%(%s)T' -1
jobtext="$*"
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
if ! flock -n "$lock" true 2>/dev/null; then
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

# The ticket goes as the lock is taken (inside the flock), so the job behind us is next in line while we run; exec replaces this shell,
# so the traps above cannot do it. VR_HEAVY_TICKET is not given on to the command, nor are the job log's VR_HEAVY__ parts.
# The shell under the lock writes the job's line as it ends (its EXIT trap), killed or not: one printf appended, under the lock, so
# no other job's line can come between, then the log is cut to its last lines when it has grown past them. A TERM, INT or HUP that
# reaches this shell is acted on once the command has ended (bash runs a trap only between commands), and logged as "killed".
# "Got the lock" is taken after the wait for the Android build below, so that wait counts as waited, not as run time (the job cannot
# run yet); a job killed in that wait logs it all as waited, with no run time.
VR_HEAVY_TICKET="$ticket" VR_HEAVY__ASKED="$asked" VR_HEAVY__JOBTEXT="$jobtext" VR_HEAVY__JOBLOG="$joblog" \
    VR_HEAVY__JOBLOG_LINES="$joblog_lines" exec flock -o "$lock" bash -c '
    [ -z "${VR_HEAVY_TICKET:-}" ] || rm -f "$VR_HEAVY_TICKET"
    got=""
    asked=$VR_HEAVY__ASKED jobtext=$VR_HEAVY__JOBTEXT joblog=$VR_HEAVY__JOBLOG keep=$VR_HEAVY__JOBLOG_LINES status=killed
    unset VR_HEAVY_TICKET VR_HEAVY__ASKED VR_HEAVY__JOBTEXT VR_HEAVY__JOBLOG VR_HEAVY__JOBLOG_LINES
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
    if [ -n "$joblog" ]; then
        trap logline EXIT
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

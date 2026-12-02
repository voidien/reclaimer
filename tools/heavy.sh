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
set -u
lock=${VR_HEAVY_LOCK:-/tmp/void-reclaimer-heavy.lock}
queue="$lock.queue"
ticket_max_minutes=${VR_HEAVY_TICKET_MAX_MINUTES:-720}
proc_locks=${VR_HEAVY_PROC_LOCKS:-/proc/locks}
usage() { # [status]: 2 (the default) prints to stderr, 0 (asked for with -h or --help) to stdout
    local status=${1:-2}
    {
        echo "usage: tools/heavy.sh COMMAND [ARGS...]   runs COMMAND as the one heavy job on this machine"
        echo "       tools/heavy.sh --queue             shows the lock's holder and the queue, without joining it"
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
    local dir args=() i text
    dir=$(readlink "/proc/$1/cwd" 2>/dev/null) || dir="?"
    case "$dir" in "$HOME"/*) dir="~${dir#"$HOME"}" ;; esac
    mapfile -d '' -t args 2>/dev/null < "/proc/$1/cmdline"
    for i in "${!args[@]}"; do
        case "${args[$i]}" in heavy | heavy.sh | */heavy.sh) args=("${args[@]:i+1}"); break ;; esac
    done
    text="${args[*]}"
    text=${text//[$'\n\t']/ }
    [ "${#text}" -le 80 ] || text="${text:0:77}..."
    echo "in $dir: ${text:-?}"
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

# tools/heavy.sh --queue. Read only: no ticket is made, none is dropped (oldest() drops, so it is not called), the lock is not taken.
show_queue() {
    local table holder child took now_ns t pid ns mtime why line tickets="" pids=" " n=0 live=0 dropped=0 loose=0 loose_lines=""
    now_ns=$(date +%s%N)
    if ! table=$(lock_table); then
        echo "lock:   cannot tell, with no $proc_locks to read ($lock)"
        table=""
    else
        holder=$(awk '$1 == "held" { print $2; exit }' <<< "$table")
        if [ -z "$holder" ]; then
            echo "lock:   free ($lock$([ -e "$lock" ] || echo ', no lock file yet'))"
        elif [ ! -d "/proc/$holder" ]; then
            echo "lock:   HELD ($lock) by pid $holder, a process this shell cannot see"
        else
            # A job of this script holds it through flock, whose child it started on taking the lock: that child's age is how long
            # it has held it. Any other holder (tools/showcase.sh's own shell) took it at some time in its life.
            child=$(pgrep -o -P "$holder" 2>/dev/null)
            if [ "$(cat "/proc/$holder/comm" 2>/dev/null)" = flock ] && [ -n "$child" ] && took=$(ran "$child") && [ -n "$took" ]; then
                took="for $(span "$took")"
            else
                took=$(ran "$holder")
                if [ -n "$took" ]; then took="(held for no longer than its process has run, $(span "$took"))"; else took="(for a time it cannot tell)"; fi
            fi
            echo "lock:   HELD ($lock) by pid $holder $took, $(job "$holder")"
        fi
    fi

    tickets=$(ls "$queue" 2>/dev/null | sort)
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
        fi
    done
    printf '%s' "$loose_lines"
    case "$live" in 0) line="no jobs waiting" ;; 1) line="1 job waiting" ;; *) line="$live jobs waiting" ;; esac
    [ "$loose" -eq 0 ] || line+=", and $loose at the lock with no ticket"
    [ "$dropped" -eq 0 ] || line+="; $dropped dead or stale ticket(s) left in place"
    echo "total:  $line"
}

# The options are handled before anything else, so they never make a ticket or wait; anything else is the command to run. A first
# word starting with "-" is never a command: --help once joined the queue and ran "--help" as a job (2026-12-01).
case "${1:-}" in
    --queue)
        [ $# -eq 1 ] || usage
        show_queue
        exit 0 ;;
    -h | --help) usage 0 ;;
    -*) echo "heavy.sh: unknown option $1" >&2; usage ;;
esac
[ $# -gt 0 ] || usage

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
# so the traps above cannot do it. VR_HEAVY_TICKET is not given on to the command.
VR_HEAVY_TICKET="$ticket" exec flock -o "$lock" bash -c '
    [ -z "${VR_HEAVY_TICKET:-}" ] || rm -f "$VR_HEAVY_TICKET"
    unset VR_HEAVY_TICKET
    while pgrep -f "[a]nvil/gradle/wrapper" >/dev/null; do
        echo "heavy.sh: waiting for the Android build" >&2
        sleep 15
    done
    VR_HEAVY_HELD=1 exec "$@"' heavy "$@"

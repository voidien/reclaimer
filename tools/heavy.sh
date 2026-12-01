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
set -u
lock=${VR_HEAVY_LOCK:-/tmp/void-reclaimer-heavy.lock}
queue="$lock.queue"
ticket_max_minutes=${VR_HEAVY_TICKET_MAX_MINUTES:-720}
if [ $# -eq 0 ]; then
    echo "usage: tools/heavy.sh COMMAND [ARGS...]" >&2
    exit 2
fi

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

# Say so when another job holds the lock, so a wait is not taken for a hang (the check and the wait can race; it only words).
if ! flock -n "$lock" true 2>/dev/null; then
    echo "heavy.sh: waiting for another heavy job to finish" >&2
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
            echo "heavy.sh: $(ls "$queue" | sort | grep -n -F "${ticket##*/}" | cut -d: -f1) in the queue, behind $first" >&2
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

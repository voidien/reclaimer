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
# The lock is /tmp/void-reclaimer-heavy.lock. flock -o keeps it out of the command, so a Gradle daemon the command starts doesn't hold
# it after the command ends.
set -u
lock=/tmp/void-reclaimer-heavy.lock
if [ $# -eq 0 ]; then
    echo "usage: tools/heavy.sh COMMAND [ARGS...]" >&2
    exit 2
fi
# Say so when another job holds the lock, so a wait is not taken for a hang (the check and the wait can race; it only words).
flock -n "$lock" true 2>/dev/null || echo "heavy.sh: waiting for another heavy job to finish" >&2
exec flock -o "$lock" bash -c '
    while pgrep -f "[a]nvil/gradle/wrapper" >/dev/null; do
        echo "heavy.sh: waiting for the Android build" >&2
        sleep 15
    done
    VR_HEAVY_HELD=1 exec "$@"' heavy "$@"

#!/usr/bin/env bash
# Runs a light job: one at a time on this machine, but beside a heavy one (tools/heavy.sh). A compile or the fast unit tests then
# need not wait ten minutes behind a verify or a full CI run (the owner's answer of 2026-11-11).
#
#   tools/light.sh ./gradlew compileJava -q
#   tools/light.sh ./gradlew compileTestJava fastTest -q
#
# Light means ./gradlew with only these tasks: compileJava, compileTestJava, classes, testClasses, fastTest. Anything else is
# refused: it starts a game or a full build, which is what ran this machine out of memory (docs/machine.md), and belongs in
# tools/heavy.sh. Beside a heavy job in the same checkout Gradle makes the two take turns on the build directory, so the gain is
# in another worktree.
#
# The lock is /tmp/void-reclaimer-light.lock; flock -o keeps it out of the command, as in tools/heavy.sh.
set -u
lock=${VR_LIGHT_LOCK:-/tmp/void-reclaimer-light.lock}
if [ $# -eq 0 ]; then
    echo "usage: tools/light.sh ./gradlew [compileJava|compileTestJava|classes|testClasses|fastTest]... [-flags]" >&2
    exit 2
fi
case "$1" in
    ./gradlew|gradlew|*/gradlew) ;;
    *) echo "light.sh: only ./gradlew compile and fastTest tasks are light; use tools/heavy.sh for: $*" >&2; exit 2 ;;
esac
tasks=0
for arg in "${@:2}"; do
    case "$arg" in
        compileJava|compileTestJava|classes|testClasses|fastTest) tasks=$((tasks + 1)) ;;
        -q|--quiet|--offline|--console=*|--tests|-i|--info) ;;
        -P*|-D*|--*) echo "light.sh: '$arg' can change what the build does; use tools/heavy.sh" >&2; exit 2 ;;
        -*) ;;
        *)
            # The word after --tests is a test filter, not a task.
            if [ "${prev:-}" = "--tests" ]; then :; else
                echo "light.sh: '$arg' is not a light task; use tools/heavy.sh for: $*" >&2; exit 2
            fi ;;
    esac
    prev=$arg
done
if [ "$tasks" -eq 0 ]; then
    echo "light.sh: no task named (a bare ./gradlew runs the default tasks); use tools/heavy.sh" >&2
    exit 2
fi
flock -n "$lock" true 2>/dev/null || echo "light.sh: waiting for another light job to finish" >&2
exec flock -o "$lock" "$@"

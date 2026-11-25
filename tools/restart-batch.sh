#!/usr/bin/env bash
# Runs the restart tests of one suite that end normally (tools/restart-batch.txt) as ONE pair of servers: every <name>BeforeRestart
# half in the first, every <name>AfterRestart half in the second, on the same world. tools/restart-test.sh boots two servers for one
# test, about 40 s whatever the test does; ten of them side by side took 44 s against about 400 s (2026-11-24). A test whose first half
# calls RestartTests.crash() cannot be in a group (it ends the JVM, and the others' second halves find no saved world), so those stay
# one pair each.
#
#   tools/restart-batch.sh main            the "main" lines of tools/restart-batch.txt
#   tools/restart-batch.sh aero [LIST]     the "aero" lines; LIST is a file in the same format
#
# A group that ends the JVM on purpose (VR_RESTART_CRASHED in the log: a test listed that crashes) says so and runs its list one pair
# at a time, as before, so the verdict is still each test's own. Any other failure is red: the tests that failed are named, as are the
# ones a half did not run (a name that is not a test, so the count differs). VR_KEEP_RESTART_WORLD=1 keeps the world, as restart-test.sh.
# VR_GAMETEST and VR_RESTART_TEST name the scripts it calls, for tools/test_restart_batch.sh.
set -u
cd "$(dirname "$0")/.."
suite=${1:?main or aero}
list=${2:-tools/restart-batch.txt}
gametest=${VR_GAMETEST:-tools/gametest.sh}
pair=${VR_RESTART_TEST:-tools/restart-test.sh}
log=build/gametest-$suite.log
case "$suite" in
  main) dir=run ;;
  aero) dir=run-aero ;;
  *) echo "unknown suite $suite (main or aero)" >&2; exit 2 ;;
esac
[ -r "$list" ] || { echo "restart-batch.sh: cannot read $list" >&2; exit 2; }
names=$(awk -v suite="$suite" '$1 == suite && NF == 2 {print $2}' "$list")
[ -n "$names" ] || { echo "restart-batch.sh: no $suite tests in $list" >&2; exit 2; }
count=$(grep -c . <<< "$names")
before=""; after=""
for name in $names; do before="$before,${name}BeforeRestart"; after="$after,${name}AfterRestart"; done
before=${before#,}; after=${after#,}
mkdir -p build

# The tests a half reported as failed, by their names in the list (a test's name in the log is lowercase). A reporter line is
# "... LogTestReporter]: <name><half> failed at x, y, z! why".
failed_in() { # half: BeforeRestart or AfterRestart
    local half=$1 got name
    grep -aoE "LogTestReporter\]: [A-Za-z0-9_]+ failed at" "$log" | awk '{print $2}' | while read -r got; do
        got=${got%"$(tr 'A-Z' 'a-z' <<< "$half")"}
        for name in $names; do
            if [ "$(tr 'A-Z' 'a-z' <<< "$name")" = "$got" ]; then got=$name; break; fi
        done
        echo "$got"
    done | sort -u | paste -sd' ' -
}

# One half's verdict: the run passed and said it ran as many tests as the list has.
half_ok() { # status half
    local status=$1 half=$2 ran failed
    if [ "$status" -eq 0 ]; then
        ran=$(grep -aoE "All [0-9]+ required tests passed" "$log" | tail -n 1 | awk '{print $2}')
        if [ "${ran:-0}" -eq "$count" ]; then return 0; fi
        echo "restart-batch $suite: the $half halves ran ${ran:-0} tests and the list has $count: a name in it is not a test" >&2
        return 1
    fi
    failed=$(failed_in "$half")
    echo "restart-batch $suite: the $half halves failed${failed:+: $failed}" >&2
    return 1
}

(flock 9; rm -rf "$dir/world") 9>"build/gametest-$suite.lock"
start=$SECONDS
echo "== $count first halves"
"$gametest" "$suite" "$before"
first=$?
if grep -aq "VR_RESTART_CRASHED" "$log"; then
    echo "restart-batch $suite: the server crashed on purpose, so a test in the group crashes: running each pair on its own." >&2
    echo "  Move the one that crashes (the pair below that says so) out of $list." >&2
    rc=0
    for name in $names; do
        "$pair" "$suite" "$name" || rc=1
    done
    exit "$rc"
fi
half_ok "$first" BeforeRestart || exit 1
echo "== $count second halves"
VR_KEEP_WORLD=1 "$gametest" "$suite" "$after"
second=$?
if [ -z "${VR_KEEP_RESTART_WORLD:-}" ]; then
    (flock 9; rm -rf "$dir/world") 9>"build/gametest-$suite.lock"
fi
half_ok "$second" AfterRestart || exit 1
echo "restart-batch $suite: $count tests passed in $((SECONDS - start)) s"

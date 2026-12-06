#!/usr/bin/env bash
# Runs GameTestSpotsTest before a GameTest run joins the heavy queue (the owner's yes, n1205d-idea-fault-spots-first). Two GameTests
# of one batch that clear the same blocks fail by turns; GameTestSpotsTest finds that in seconds from the source, but before this it
# ran only in a ship's fastTest, so a clash in a new test came out after a wait in the heavy queue and a GameTest server's start.
# tools/heavy.sh calls this with its command before it takes a ticket:
#
#   tools/spots-first.sh COMMAND [ARGS...]
#
# It exits 0 at once, checking nothing, when:
#   - the command runs no GameTest: only tools/gametest.sh main|aero|restart, tools/gametest-warm.sh run and tools/fault.py with a
#     "main ...", "aero ..." or "restart ..." target run one (a ship or a verify runs fastTest first, which holds this test);
#   - VR_HEAVY_SPOTS=0, or VR_HEAVY_HELD=1 (a job inside a heavy job, already past this);
#   - the folder has no GameTestSpotsTest (an older checkout);
#   - nothing under the GameTest folder differs from where the branch left origin/main (main is green, so its spots are apart):
#     committed, staged, changed or new files all count.
# Otherwise it runs the test in the light lane (tools/light.sh ./gradlew fastTest --rerun --tests ...GameTestSpotsTest -q), which
# boots no game and runs beside a heavy job, and exits 0 when it passes. When it fails it prints the test's failure, says how to run
# anyway, and exits 1: heavy.sh then queues nothing.
#
# For its tests: VR_SPOTS_CHECK names an executable run in place of the light run, VR_SPOTS_BASE the ref to compare with (origin/main).
set -u

runs_gametest() {
    local tool=${1:-}
    [ "$tool" = bash ] || [ "$tool" = python3 ] || [ "$tool" = python3.12 ] && { shift; tool=${1:-}; }
    # python3 -I tools/fault.py: the interpreter's own flags come before the script.
    while [ "${tool:0:1}" = - ]; do shift; tool=${1:-}; done
    shift || return 1
    case "${tool##*/}" in
        gametest.sh) case "${1:-}" in main | aero | restart) return 0 ;; esac ;;
        gametest-warm.sh) [ "${1:-}" = run ] && return 0 ;;
        fault.py)
            local word
            for word in "$@"; do
                case "$word" in "main "* | "aero "* | "restart "*) return 0 ;; esac
            done ;;
    esac
    return 1
}

runs_gametest "$@" || exit 0
[ "${VR_HEAVY_SPOTS:-1}" != 0 ] || exit 0
[ "${VR_HEAVY_HELD:-}" != 1 ] || exit 0

test_class=com.voidreclaimer.gametest.GameTestSpotsTest
[ -f src/test/java/com/voidreclaimer/gametest/GameTestSpotsTest.java ] || exit 0
folder=src/main/java/com/voidreclaimer/gametest
base=$(git merge-base HEAD "${VR_SPOTS_BASE:-origin/main}" 2>/dev/null) || base=""
if [ -n "$base" ] && git diff --quiet "$base" -- "$folder" 2>/dev/null \
    && [ -z "$(git ls-files --others --exclude-standard -- "$folder" 2>/dev/null)" ]; then
    exit 0
fi

echo "spots-first: the GameTests changed; checking their spots apart first (GameTestSpotsTest, light lane)" >&2
results=build/test-results/fastTest/TEST-$test_class.xml
# An old result must not stand in for this run's: a compile error leaves none.
rm -f "$results"
if [ -n "${VR_SPOTS_CHECK:-}" ]; then
    "$VR_SPOTS_CHECK" > /dev/null 2>&1
else
    tools/light.sh ./gradlew fastTest --rerun --tests "$test_class" -q > /dev/null 2>&1
fi
status=$?
[ "$status" -eq 0 ] && exit 0

if [ -f "$results" ] && grep -q "<failure" "$results"; then
    # The failure's message: the clashing tests and their cubes, as GameTestSpotsTest words them.
    sed -n '/<failure/,/<\/failure>/p' "$results" | sed 's/&quot;/"/g; s/&lt;/</g; s/&gt;/>/g; s/&amp;/\&/g' | head -30 >&2
    echo "spots-first: GameTestSpotsTest failed: two tests clear the same blocks, so the run was not queued." >&2
else
    echo "spots-first: GameTestSpotsTest did not run (exit $status; a compile error?): the run was not queued. Try:" >&2
    echo "  tools/light.sh ./gradlew fastTest --rerun --tests $test_class -q" >&2
fi
echo "spots-first: to queue it anyway, VR_HEAVY_SPOTS=0 tools/heavy.sh ..." >&2
exit 1

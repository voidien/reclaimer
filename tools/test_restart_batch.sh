#!/usr/bin/env bash
# Tests tools/restart-batch.sh against a stand-in for tools/gametest.sh and for tools/restart-test.sh, in a made-up checkout: no server,
# no Gradle. That the first halves run in one server and the second halves in another on the same world, that the world is fresh at the
# start and gone at the end, that a first half that ends the JVM sends the group back to one pair a test, that a failed half names its
# tests, and that a name which is not a test (a count that differs from the list's) is red.
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
mkdir -p "$tmp/tools" "$tmp/build"
cp tools/restart-batch.sh "$tmp/tools/"
cat > "$tmp/tools/restart-batch.txt" <<'L'
# a comment line, and a line with more words than a test line: not tests
main aOne
main aTwoShell2
aero aThree

main  aFour
L
# The stand-in for tools/gametest.sh: records its call, then ends as the file "mode" says. A test's name in a log is lowercase.
cat > "$tmp/tools/fake-gametest.sh" <<'G'
#!/usr/bin/env bash
root=$(dirname "$0")/..
suite=$1 filter=$2
dir=run; [ "$suite" = aero ] && dir=run-aero
log=build/gametest-$suite.log
case "$filter" in *BeforeRestart*) half=before ;; *) half=after ;; esac
echo "gametest $suite $half keep=${VR_KEEP_WORLD:-} saved=$([ -e $dir/world/saved ] && echo yes || echo no) $filter" >> "$root/calls"
n=$(tr ',' '\n' <<< "$filter" | grep -c .)
mode=$(cat "$root/mode")
mkdir -p "$dir/world"
[ "$half" = before ] && echo saved > "$dir/world/saved"
case "$mode:$half" in
  crash:before) echo VR_RESTART_CRASHED > "$log"; exit 42 ;;
  failbefore:before) printf '%s\n' "[1] [Server thread/ERROR] [minecraft/LogTestReporter]: atwoshell2beforerestart failed at 1, 2, 3! no" "1 required tests failed :(" > "$log"; exit 1 ;;
  failafter:after) printf '%s\n' "[1] [Server thread/ERROR] [minecraft/LogTestReporter]: aoneafterrestart failed at 1, 2, 3! no" "[2] [Server thread/ERROR] [minecraft/LogTestReporter]: afourafterrestart failed at 4, 5, 6! no" "2 required tests failed :(" > "$log"; exit 1 ;;
  short:*) echo "[1] [Server thread/INFO] [minecraft/GameTestServer]: All $((n - 1)) required tests passed :)" > "$log"; exit 0 ;;
  *) echo "[1] [Server thread/INFO] [minecraft/GameTestServer]: All $n required tests passed :)" > "$log"; exit 0 ;;
esac
G
# The stand-in for tools/restart-test.sh: records the pair, and fails the one that "pairfails" names.
cat > "$tmp/tools/fake-pair.sh" <<'P'
#!/usr/bin/env bash
root=$(dirname "$0")/..
echo "pair $1 $2" >> "$root/calls"
[ "$2" != "$(cat "$root/pairfails" 2>/dev/null)" ]
P
chmod +x "$tmp/tools/"*.sh
batch=$tmp/tools/restart-batch.sh
export VR_GAMETEST=tools/fake-gametest.sh VR_RESTART_TEST=tools/fake-pair.sh
unset VR_KEEP_RESTART_WORLD
run() { # mode [suite]   prints the status; the calls and the output are in $tmp
    echo "$1" > "$tmp/mode"; : > "$tmp/calls"
    rm -rf "$tmp/run" "$tmp/run-aero"
    mkdir -p "$tmp/run/world" "$tmp/run-aero/world"; echo old > "$tmp/run/world/saved"; echo old > "$tmp/run-aero/world/saved"
    "$batch" "${2:-main}" > "$tmp/out" 2>&1
    echo $?
}
calls() { sed 's/ [a-zA-Z0-9,]*Restart[a-zA-Z0-9,]*$//' "$tmp/calls" | paste -sd';' -; }

check "a good group passes" 0 "$(run pass)"
check "its first halves run in one server on a fresh world, its second halves in another on the same one" \
    "gametest main before keep= saved=no;gametest main after keep=1 saved=yes" "$(calls)"
check "the filter names every test's first half, the comment and the other suite left out" \
    "aOneBeforeRestart,aTwoShell2BeforeRestart,aFourBeforeRestart" "$(sed -n 1p "$tmp/calls" | awk '{print $NF}')"
check "the second half's filter has the same tests" "aOneAfterRestart,aTwoShell2AfterRestart,aFourAfterRestart" "$(sed -n 2p "$tmp/calls" | awk '{print $NF}')"
check "the world is gone at the end" no "$([ -e "$tmp/run/world" ] && echo yes || echo no)"
check "and said how many passed" 1 "$(grep -c '^restart-batch main: 3 tests passed' "$tmp/out")"
check "the Aeronautics suite has its own tests and world" 0 "$(run pass aero)"
check "one test, one name" "gametest aero before keep= saved=no;gametest aero after keep=1 saved=yes" "$(calls)"
check "the Aeronautics world is gone" no "$([ -e "$tmp/run-aero/world" ] && echo yes || echo no)"

check "a first half that ends the JVM sends the group to one pair a test" 0 "$(run crash)"
check "each pair is run, in the list's order" "gametest main before keep= saved=no;pair main aOne;pair main aTwoShell2;pair main aFour" "$(calls)"
check "and it says so" 1 "$(grep -c 'crashed on purpose' "$tmp/out")"
echo aTwoShell2 > "$tmp/pairfails"
check "a pair that fails is red" 1 "$(run crash)"
check "and the others still ran" "gametest main before keep= saved=no;pair main aOne;pair main aTwoShell2;pair main aFour" "$(calls)"
rm -f "$tmp/pairfails"

check "a first half that fails is red" 1 "$(run failbefore)"
check "naming the test" 1 "$(grep -c 'BeforeRestart halves failed: aTwoShell2$' "$tmp/out")"
check "with no second half after it" "gametest main before keep= saved=no" "$(calls)"
check "a second half that fails is red" 1 "$(run failafter)"
check "naming each test, by its name in the list" 1 "$(grep -c 'AfterRestart halves failed: aFour aOne$' "$tmp/out")"
check "and the world still goes" no "$([ -e "$tmp/run/world" ] && echo yes || echo no)"
check "a run that ran fewer tests than the list has is red" 1 "$(run short)"
check "and says the list has a name that is not a test" 1 "$(grep -c 'ran 2 tests and the list has 3' "$tmp/out")"
check "VR_KEEP_RESTART_WORLD keeps the world" yes "$(echo pass > "$tmp/mode"; VR_KEEP_RESTART_WORLD=1 "$batch" main > /dev/null 2>&1; [ -e "$tmp/run/world" ] && echo yes || echo no)"

"$batch" other > /dev/null 2>&1; check "an unknown suite is refused" 2 $?
"$batch" main "$tmp/nothing.txt" > /dev/null 2>&1; check "a missing list is refused" 2 $?
printf 'aero aThree\n' > "$tmp/aero-only.txt"
"$batch" main "$tmp/aero-only.txt" > /dev/null 2>&1; check "a suite with no tests in the list is refused" 2 $?
"$batch" > /dev/null 2>&1; check "no arguments are refused" 1 $?

# The real list: every line is "suite name" with a known suite, the names are words, and no test is listed twice.
real=tools/restart-batch.txt
bad=$(awk '$1 !~ /^#/ && NF && !(NF == 2 && ($1 == "main" || $1 == "aero") && $2 ~ /^[A-Za-z0-9_]+$/)' "$real")
check "the real list has only comments and suite-name lines" "" "$bad"
check "no test is listed twice" "" "$(awk '$1 !~ /^#/ && NF {print $2}' "$real" | sort | uniq -d)"
check "the real list has main and aero tests" 2 "$(awk '$1 == "main" || $1 == "aero" {print $1}' "$real" | sort -u | wc -l)"

[ "$fails" -eq 0 ] && echo "all restart-batch.sh tests passed"
exit "$fails"

#!/usr/bin/env bash
# Tests tools/ci-lanes.sh: that the lanes together hold every restart test once, whatever their number, that it reads the workflow as
# tools/ci-local.sh needs (names with digits too), and that a lane that does not exist is refused.
set -u
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
fails=0
check() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $2, got $3)"; fails=$((fails + 1)); fi; }
lanes=$PWD/tools/ci-lanes.sh
join() { paste -sd, -; }

# A small workflow shaped like build.yml: the main job's matrix of five tests, then the Aeronautics job's three steps.
cat > "$tmp/small.yml" <<'Y'
jobs:
  restart:
    strategy:
      matrix:
        test:
          - aOne
          - aTwo
          - aShell2Survives
          - aFour
          - aFive
    steps:
      - name: ${{ matrix.test }}
        run: tools/restart-test.sh main ${{ matrix.test }}
  aeronautics:
    steps:
      - name: A
        run: tools/restart-test.sh aero heldShip
      - name: B
        run: tools/restart-test.sh aero drifting_2
      - name: C
        run: tools/restart-test.sh aero orbit
Y

check "one lane holds all, the Aeronautics tests first" \
    "aero heldShip,aero drifting_2,aero orbit,main aOne,main aTwo,main aShell2Survives,main aFour,main aFive" \
    "$("$lanes" 1 1 "$tmp/small.yml" | join)"
check "lane 1 of 2 takes every other test, from the first" \
    "aero heldShip,aero orbit,main aTwo,main aFour" "$("$lanes" 2 1 "$tmp/small.yml" | join)"
check "lane 2 of 2 takes the rest" \
    "aero drifting_2,main aOne,main aShell2Survives,main aFive" "$("$lanes" 2 2 "$tmp/small.yml" | join)"
check "--aero-only leaves the main matrix out" \
    "aero heldShip,aero drifting_2,aero orbit" "$("$lanes" --aero-only 1 1 "$tmp/small.yml" | join)"
check "--aero-only splits the Aeronautics tests too" \
    "aero drifting_2" "$("$lanes" --aero-only 2 2 "$tmp/small.yml" | join)"

# A batch list (tools/restart-batch.txt's shape): its tests leave the list, and a "batch SUITE" line for each suite stands for them, first.
cat > "$tmp/batch.txt" <<'B'
# a comment, and a line that is not "suite name" is no test
main aTwo
main aFive
aero orbit
main aNotInTheWorkflow
B
check "--batch puts a unit for each suite first and takes its tests out of the list" \
    "batch aero,batch main,aero heldShip,aero drifting_2,main aOne,main aShell2Survives,main aFour" \
    "$("$lanes" --batch "$tmp/batch.txt" 1 1 "$tmp/small.yml" | join)"
check "with --aero-only only the Aeronautics unit, in either order" \
    "batch aero,aero heldShip,aero drifting_2" "$("$lanes" --aero-only --batch "$tmp/batch.txt" 1 1 "$tmp/small.yml" | join)"
check "the options go in either order" \
    "batch aero,aero heldShip,aero drifting_2" "$("$lanes" --batch "$tmp/batch.txt" --aero-only 1 1 "$tmp/small.yml" | join)"
check "a batch of no test in the workflow makes no unit" \
    "aero heldShip,aero drifting_2,aero orbit,main aOne,main aTwo,main aShell2Survives,main aFour,main aFive" \
    "$(printf 'main aNotInTheWorkflow\n' > "$tmp/none.txt"; "$lanes" --batch "$tmp/none.txt" 1 1 "$tmp/small.yml" | join)"
check "lane 1 of 2 with a batch takes every other line, from the first" \
    "batch aero,aero heldShip,main aOne,main aFour" "$("$lanes" --batch "$tmp/batch.txt" 2 1 "$tmp/small.yml" | join)"
for n in 1 2 3 5 8; do
    got=$(for l in $(seq 1 "$n"); do "$lanes" --batch "$tmp/batch.txt" "$n" "$l" "$tmp/small.yml"; done | sort | paste -sd, -)
    check "$n lanes with a batch hold every line once" \
        "aero drifting_2,aero heldShip,batch aero,batch main,main aFour,main aOne,main aShell2Survives" "$got"
done
"$lanes" --batch "$tmp/missing.txt" 1 1 "$tmp/small.yml" 2>/dev/null; check "a missing batch list is refused" 2 $?
"$lanes" --batch 2>/dev/null; check "--batch with no file is refused" 1 $?

# Whatever the number of lanes, together they hold each test once.
all=$("$lanes" 1 1 "$tmp/small.yml" | sort)
for n in 1 2 3 4 5 8 9 12; do
    got=$(for l in $(seq 1 "$n"); do "$lanes" "$n" "$l" "$tmp/small.yml"; done | sort)
    check "$n lanes hold every test once" "$all" "$got"
done
check "a lane past the last test is empty" "" "$("$lanes" 12 12 "$tmp/small.yml" | join)"

"$lanes" 2 0 "$tmp/small.yml" 2>/dev/null; check "lane 0 is refused" 2 $?
"$lanes" 2 3 "$tmp/small.yml" 2>/dev/null; check "a lane past LANES is refused" 2 $?
"$lanes" two 1 "$tmp/small.yml" 2>/dev/null; check "a word for LANES is refused" 2 $?
check "and said so, not left to awk" "ci-lanes.sh: LANES and LANE are numbers" "$("$lanes" two 1 "$tmp/small.yml" 2>&1)"
"$lanes" 2 -1 "$tmp/small.yml" 2>/dev/null; check "a negative lane is refused" 2 $?
"$lanes" 2 1 "$tmp/missing.yml" 2>/dev/null; check "a missing workflow is refused" 2 $?
"$lanes" 2>/dev/null; check "no arguments are refused" 1 $?

# The real workflow: its tests are found, and two lanes differ by at most one test.
real=.github/workflows/build.yml
total=$("$lanes" 1 1 | wc -l)
mains=$("$lanes" 1 1 | grep -c '^main ')
aeros=$("$lanes" 1 1 | grep -c '^aero ')
[ "$mains" -ge 20 ]; check "build.yml's matrix is found (20 or more main tests)" 0 $?
[ "$aeros" -ge 3 ]; check "build.yml's Aeronautics steps are found (3 or more)" 0 $?
one=$("$lanes" 2 1 | wc -l)
two=$("$lanes" 2 2 | wc -l)
diff=$((one > two ? one - two : two - one))
[ "$diff" -le 1 ]; check "two lanes differ by at most one test" 0 $?
# The real batch list: a unit for each suite, and every other test of build.yml once, none of the listed.
real_batch=tools/restart-batch.txt
if [ -r "$real_batch" ]; then
    listed=$(awk '$1 !~ /^#/ && NF == 2' "$real_batch" | wc -l)
    lines=$("$lanes" --batch "$real_batch" 1 1 | wc -l)
    check "the real batch is two units and the tests left over" "$((total - listed + 2))" "$lines"
    check "the units come first" "batch aero,batch main" "$("$lanes" --batch "$real_batch" 1 1 | head -n 2 | join)"
fi

check "two lanes add up to all of build.yml's tests" "$total" "$((one + two))"

[ "$fails" -eq 0 ] && echo "all ci-lanes.sh tests passed"
exit "$fails"

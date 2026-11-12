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
check "two lanes add up to all of build.yml's tests" "$total" "$((one + two))"

[ "$fails" -eq 0 ] && echo "all ci-lanes.sh tests passed"
exit "$fails"

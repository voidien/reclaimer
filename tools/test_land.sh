#!/usr/bin/env bash
# Tests tools/land.sh on a throwaway repository whose origin is a local bare repository: what lands, what is refused, and that a
# refusal leaves main alone.
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
g() { git -c user.name=t -c user.email=t@t "$@"; }
git init -q --bare -b main "$dir/forge.git"
git clone -q "$dir/forge.git" "$dir/work" 2>/dev/null
cd "$dir/work"
mkdir tools
cp "$here/land.sh" "$here/verified.sh" "$here/rule-files.txt" tools/
echo one > code.txt
g add -A && g commit -q -m root && git push -q origin HEAD:main
list=.git/void-reclaimer-verified
main() { git --git-dir="$dir/forge.git" rev-parse main; }
fail() { echo "FAIL $1"; exit 1; }
expect() { # name status command...
    local name=$1 want=$2 got=0
    shift 2
    "$@" >/dev/null 2>&1 || got=$?
    [ "$got" = "$want" ] || fail "$name: wanted exit $want, got $got"
}

git checkout -q -b unchecked main; echo two > code.txt; g commit -qam unchecked
before=$(main)
expect "code that has not passed" 3 tools/land.sh unchecked
[ "$(main)" = "$before" ] || fail "a refused branch changed main"

git checkout -q -b notes origin/main; mkdir -p docs; echo hi > docs/notes.md; g add -A; g commit -qm notes
expect "docs need no check" 0 tools/land.sh notes "Some notes"
[ "$(git --git-dir="$dir/forge.git" log -1 --format=%s main)" = "Merge notes: Some notes" ] || fail "the merge title"
[ "$(git --git-dir="$dir/forge.git" rev-list --parents -1 main | wc -w)" = 3 ] || fail "the merge has two parents"

git checkout -q -b rules origin/main; mkdir -p .claude/skills/verify; echo hi > .claude/skills/verify/SKILL.md; g add -A; g commit -qm rules
before=$(main)
expect "a skill the unit tests read needs the check" 3 tools/land.sh rules
git checkout -q -b instructions origin/main; echo hi > CLAUDE.md; g add -A; g commit -qm instructions
expect "CLAUDE.md needs the check" 3 tools/land.sh instructions
git checkout -q -b issue origin/main; mkdir -p docs/known-issues; echo hi > docs/known-issues/L1.md; g add -A; g commit -qm issue
expect "a known issue's file needs the check (the list is built from it)" 3 tools/land.sh issue
git checkout -q -b listed origin/main; mkdir -p docs; echo hi > docs/known-issues.md; g add -A; g commit -qm listed
expect "the built list needs the check" 3 tools/land.sh listed
[ "$(main)" = "$before" ] || fail "a refused docs branch changed main"

git checkout -q -b checked origin/main; echo three > more.txt; g add -A; g commit -qm checked; git push -q origin checked
git rev-parse HEAD >> "$list"
printf 'Why it changed.\n' > ../body.md
expect "a checked branch" 0 tools/land.sh checked "Checked work" ../body.md
git --git-dir="$dir/forge.git" log -1 --format=%B main | grep -qx "Why it changed." || fail "the body is in the merge"
git --git-dir="$dir/forge.git" rev-parse -q --verify refs/heads/checked >/dev/null && fail "the landed branch is still on origin"
[ "$(git rev-parse HEAD)" = "$(main)" ] || fail "the primary checkout moved to the new main"
[ "$(git rev-parse refs/heads/main)" = "$(main)" ] || fail "the local main moved forward to the new main"

git checkout -q -b clash "$(git rev-list --max-parents=0 HEAD)"; echo four > code.txt; g commit -qam clash
git checkout -q -b clash-main origin/main; echo five > code.txt; g commit -qam clash-main; git rev-parse HEAD >> "$list"
expect "the main side" 0 tools/land.sh clash-main
git checkout -q clash
expect "an unchecked conflict is refused as a conflict" 1 tools/land.sh clash
tools/land.sh clash 2>&1 | grep -q "does not merge cleanly" || fail "the reason given for an unchecked conflict"
git rev-parse HEAD >> "$list"
before=$(main)
expect "a conflict" 1 tools/land.sh clash
[ "$(main)" = "$before" ] || fail "a conflict changed main"

git checkout -q -b refused origin/main; echo six > other.txt; g add -A; g commit -qm refused; git rev-parse HEAD >> "$list"
printf '#!/bin/sh\nexit 1\n' > "$dir/forge.git/hooks/pre-receive"; chmod +x "$dir/forge.git/hooks/pre-receive"
before=$(main)
expect "a refused push" 1 tools/land.sh refused
[ "$(main)" = "$before" ] || fail "a refused push changed main"
rm "$dir/forge.git/hooks/pre-receive"

# Two game-code branches checked on the same main: the second to land is told the count again, with the first in it, and no
# number is written anywhere.
cp "$here/ci_due.py" tools/ci_due.py
g add -A && g commit -q -m "the counter tool" && git push -q origin HEAD:main
git checkout -q -b count-base origin/main; echo "**Full CI** last ran green on $(git rev-parse --short=9 HEAD) (a day). When it runs, who runs it" > HANDOFF.md; g add -A; g commit -qm "the last run"
git rev-parse HEAD >> "$list"
expect "the counter's base" 0 tools/land.sh count-base
git checkout -q -b count-one origin/main; mkdir -p src/main; echo a > src/main/A.java
g add -A; g commit -qm one; git rev-parse HEAD >> "$list"
git checkout -q -b count-two origin/main; mkdir -p src/main; echo b > src/main/B.java
g add -A; g commit -qm two; git rev-parse HEAD >> "$list"
expect "the first counted branch" 0 tools/land.sh count-one
out=$(tools/land.sh count-two 2>&1) || fail "the second counted branch: $out"
grep -q "Full CI: not due: 2 of 10 game-code merges.*Counted again at the landing: main moved during the checks" <<< "$out" || fail "the second landing is counted again: $out"
git --git-dir="$dir/forge.git" show main:HANDOFF.md | grep -q "^\*\*Full CI\*\* last ran green on" || fail "the landing changed HANDOFF.md"
git --git-dir="$dir/forge.git" show main:src/main/A.java >/dev/null 2>&1 || fail "the recounted merge lost the first branch"
git --git-dir="$dir/forge.git" show main:src/main/B.java >/dev/null 2>&1 || fail "the recounted merge lost its own branch"

# Two branches that each fix a known issue, checked on the same main: they merge without a conflict, and the list that lands is the one
# the merged files make (2026-12-21: main went red on a count one too high).
cp "$here/known_issues.py" tools/known_issues.py
git checkout -q -b issues-base origin/main; mkdir -p docs/known-issues
printf '# Known issues\n\n<!-- count -->\n\n## Ships\n<!-- issues -->\n\nBetween.\n\n## Earth\n<!-- issues -->\n' > docs/known-issues/_layout.md
for n in 1 2; do printf 'area: Ships\n\nShip issue %s.\n' $n > docs/known-issues/ship-$n.md; printf 'area: Earth\n\nEarth issue %s.\n' $n > docs/known-issues/earth-$n.md; done
python3 tools/known_issues.py; g add -A; g commit -qm "four issues"; git rev-parse HEAD >> "$list"
expect "the issues' base" 0 tools/land.sh issues-base
for area in ship earth; do
    git checkout -q -b "fix-$area" issues-base; rm "docs/known-issues/$area-1.md"
    python3 tools/known_issues.py; g commit -qam "fix $area"; git rev-parse HEAD >> "$list"
done
expect "the first fix" 0 tools/land.sh fix-ship
expect "the second fix" 0 tools/land.sh fix-earth
git checkout -q -B landed origin/main
grep -q '^\*\*2 open now' docs/known-issues.md || fail "the landed list counts $(grep -o '[0-9]* open now' docs/known-issues.md), not 2"
python3 tools/known_issues.py --check || fail "the landed list is not what the landed files make"
[ "$(python3 tools/known_issues.py --land "$(git rev-parse 'HEAD^{tree}')")" = "$(git rev-parse 'HEAD^{tree}')" ] || fail "a right list changed the tree"
# An issue the build refuses stops the landing.
git checkout -q -b bad-issue origin/main; printf 'area: Nowhere\n\nLost.\n' > docs/known-issues/lost.md; g add -A; g commit -qm bad; git rev-parse HEAD >> "$list"
before=$(main)
expect "an issue in no area" 1 tools/land.sh bad-issue
[ "$(main)" = "$before" ] || fail "an issue in no area changed main"

git remote set-url origin "$dir/missing.git"
expect "no origin" 4 tools/land.sh refused
echo "ok land.sh"

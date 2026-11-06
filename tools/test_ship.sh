#!/usr/bin/env bash
# Tests that tools/ship.sh hands over to main's copy of itself when merging main brings a newer one, on a throwaway repository
# with stand-ins for Gradle, tools/verify.sh and tools/land.sh.
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
g() { git -c user.name=t -c user.email=t@t "$@"; }
git init -q --bare -b main "$dir/forge.git"
git clone -q "$dir/forge.git" "$dir/work" 2>/dev/null
cd "$dir/work"
mkdir tools
cp "$here/ship.sh" tools/ship.sh
printf '#!/bin/sh\nexit 0\n' > gradlew
printf '#!/bin/sh\necho "verify ran"\n' > tools/verify.sh
printf '#!/bin/sh\necho "landed $1"\n' > tools/land.sh
printf 'print("ok")\n' > tools/progression.py
chmod +x gradlew tools/*.sh
printf 'build/\n' > .gitignore
mkdir build
g add -A && g commit -q -m root && git branch -M main && git push -q origin main
echo body > ../body.md
fail() { echo "FAIL $1"; exit 1; }

git checkout -q -b same
echo a > a.txt
out=$(bash tools/ship.sh "a" "A" ../body.md 2>&1) || fail "a plain ship: $out"
grep -q "landed same" <<< "$out" || fail "a plain ship lands: $out"
grep -q "newer tools/ship.sh" <<< "$out" && fail "a plain ship said main's copy was newer"

git checkout -q -b faulted origin/main
echo c > c.txt
echo '[]' > .fault-backup.json
out=$(bash tools/ship.sh "c" "C" ../body.md 2>&1) && fail "a ship with a fault still in went on: $out"
grep -q "fault.py --restore" <<< "$out" || fail "a fault still in says how to put it back: $out"
[ "$(git log -1 --format=%s)" = "c" ] && fail "a fault still in was committed"
rm .fault-backup.json c.txt

git checkout -q -b old origin/main
git checkout -q main && git merge -q --ff-only origin/main
sed -i 's/^ship() {$/ship() {\n    echo "the new copy ran"; exit 0/' tools/ship.sh
g commit -qam "a newer ship.sh" && git push -q origin HEAD:main
git checkout -q old
echo b > b.txt
out=$(bash tools/ship.sh "b" "B" ../body.md 2>&1) || fail "an old branch: $out"
grep -q "the new copy ran" <<< "$out" || fail "main's newer copy takes over: $out"
grep -q "landed old" <<< "$out" && fail "the old copy went on after the merge"
echo "ok ship.sh"

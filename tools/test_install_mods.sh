#!/usr/bin/env bash
# tools/install-mods.sh on a throwaway target: bash tools/test_install_mods.sh
set -u
here=$(cd "$(dirname "$0")" && pwd)
dir=$(mktemp -d); trap 'rm -rf "$dir"' EXIT
fail() { echo "FAIL $*"; exit 1; }
export VR_MODS_DIR=$dir/mods
out=$(bash "$here/install-mods.sh" --check) && fail "nothing installed, and the check passed: $out"
grep -q "BEHIND  reclaimer-guard: installed none" <<< "$out" || fail "the check names what is missing: $out"
[ ! -e "$dir/mods" ] || fail "the check copied something"
out=$(bash "$here/install-mods.sh") || fail "the install: $out"
grep -q "copied  solo" <<< "$out" || fail "the install says what it copied: $out"
cmp -s "$here/claude-mods/solo/hooks/register.ts" "$dir/mods/solo/hooks/register.ts" || fail "the mod's code is not there"
bash "$here/install-mods.sh" --check > /dev/null || fail "after the install the check still fails"
# An older installed copy is behind and is replaced, stale files and all; the engine's types folder stays.
sed -i 's/"version": "[0-9.]*"/"version": "0.0.9"/' "$dir/mods/solo/.claude-plugin/plugin.json"
mkdir -p "$dir/mods/solo/.claude-plugin/types" && echo t > "$dir/mods/solo/.claude-plugin/types/x.d.ts" && echo old > "$dir/mods/solo/hooks/gone.ts"
out=$(bash "$here/install-mods.sh" --check) && fail "an older copy passed the check: $out"
grep -q "BEHIND  solo: installed 0.0.9" <<< "$out" || fail "the check names the older copy: $out"
bash "$here/install-mods.sh" > /dev/null || fail "the second install"
[ ! -e "$dir/mods/solo/hooks/gone.ts" ] || fail "a stale file stayed"
[ -e "$dir/mods/solo/.claude-plugin/types/x.d.ts" ] || fail "the engine's types were removed"
# A newer installed copy (a mod being worked on) is left alone.
sed -i 's/"version": "[0-9.]*"/"version": "9.0.0"/' "$dir/mods/solo/.claude-plugin/plugin.json"
out=$(bash "$here/install-mods.sh") || fail "the third install"
grep -q "ok      solo 9.0.0" <<< "$out" || fail "a newer installed copy was replaced: $out"
echo "ok install-mods.sh"

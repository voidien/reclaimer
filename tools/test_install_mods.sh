#!/usr/bin/env bash
# tools/install-mods.sh on a throwaway target: bash tools/test_install_mods.sh
set -u
here=$(cd "$(dirname "$0")" && pwd)
dir=$(mktemp -d); trap 'rm -rf "$dir"' EXIT
fail() { echo "FAIL $*"; exit 1; }
export VR_MODS_DIR=$dir/mods VR_CLAUDE_SETTINGS=$dir/settings.json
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
# A copied mod that the settings' CLAUDE_CODE_PLUGIN_DIRS does not name is off: the install says so and the check fails.
dirs=$(cd "$dir/mods" && for m in */; do printf '%s:' "$dir/mods/${m%/}"; done)
printf '{"env": {"CLAUDE_CODE_PLUGIN_DIRS": "%s"}}' "${dirs%:}" > "$dir/settings.json"
out=$(bash "$here/install-mods.sh" --check) || fail "every mod loaded, and the check failed: $out"
printf '{"env": {"CLAUDE_CODE_PLUGIN_DIRS": "%s"}}' "$(sed "s|$dir/mods/solo:||; s|:$dir/mods/solo\$||" <<< "${dirs%:}")" > "$dir/settings.json"
out=$(bash "$here/install-mods.sh" --check) && fail "a mod the settings do not load passed the check: $out"
grep -q "OFF     solo 9.0.0: installed, but CLAUDE_CODE_PLUGIN_DIRS" <<< "$out" || fail "the check names the mod that is off: $out"
grep -q "enable-everywhere.sh" <<< "$out" || fail "the check says how to load it: $out"
rm -rf "$dir/mods/solo"
out=$(bash "$here/install-mods.sh") || fail "the fourth install: $out"
grep -q "copied  solo .*does not load it" <<< "$out" || fail "the install says a copied mod is off: $out"
echo '{"env": {}}' > "$dir/settings.json"
bash "$here/install-mods.sh" --check > /dev/null || fail "settings with no list of mods failed the check"
echo "ok install-mods.sh"

#!/usr/bin/env bash
# Installs the Claude Code mods this project's rules lean on (tools/claude-mods/: reclaimer-guard, solo, answers-export) into ~/.claude/mods,
# so both machines run the same ones. They live in the repository because a rule that a mod enforces (no push to main, no edit in
# the primary checkout, the away-work opt-in, the full CI's timer) is only as good as the copy each machine has.
#
#   tools/install-mods.sh           copies every mod whose version here is newer than the one installed (or that is not installed)
#   tools/install-mods.sh --check   copies nothing: lists what is behind and exits 1 if anything is, 0 if all are current
#
# The solo mod runs --check when a stretch is asked for and refuses to start one while it exits 1 (the owner, 2026-11-28). A
# machine whose solo mod is older than 0.3.0 cannot refuse: its first start runs this script by the line in HANDOFF.md. A running
# session keeps the mods it loaded: restart Claude Code after an install. VR_MODS_DIR moves the target (the tool's test uses it).
# A mod is loaded only when CLAUDE_CODE_PLUGIN_DIRS in the env block of ~/.claude/settings.json names its folder
# (~/.claude/mods/enable-everywhere.sh writes that list): a copied mod outside it is "OFF", and --check fails for it as for a
# mod that is behind (2026-12-05: answers-export was installed and reported current, but never loaded). A settings file with
# no such list says nothing, so the check passes there. VR_CLAUDE_SETTINGS moves the file (the tool's test uses it).
# A mod changed in ~/.claude/mods comes back here by hand: copy it over tools/claude-mods/NAME (not its .claude-plugin/types),
# raise its version, and ship.
set -u
here=$(cd "$(dirname "$0")" && pwd)
target=${VR_MODS_DIR:-$HOME/.claude/mods}
check=0
[ "${1:-}" = "--check" ] && check=1
version() { python3 -c 'import json,sys; print(json.load(open(sys.argv[1])).get("version","0"))' "$1" 2>/dev/null || echo none; }
settings=${VR_CLAUDE_SETTINGS:-$HOME/.claude/settings.json}
# The folders the settings load, one a line, or nothing when the file has no list (then every mod counts as loaded).
loaded=$(python3 -c 'import json,sys
try: d=json.load(open(sys.argv[1])).get("env",{}).get("CLAUDE_CODE_PLUGIN_DIRS")
except Exception: d=None
print("\n".join(p.rstrip("/") for p in d.split(":") if p) if isinstance(d,str) else "")' "$settings")
off() { [ -n "$loaded" ] && ! grep -qxF "${1%/}" <<< "$loaded"; }
hint="run ~/.claude/mods/enable-everywhere.sh, then restart Claude Code"
newer() { python3 -c 'import sys; v=lambda s:[int(p) if p.isdigit() else 0 for p in s.split(".")]; sys.exit(0 if v(sys.argv[1]) > v(sys.argv[2]) else 1)' "$1" "$2"; }
behind=0
for manifest in "$here"/claude-mods/*/.claude-plugin/plugin.json; do
    mod=$(basename "$(dirname "$(dirname "$manifest")")")
    ours=$(version "$manifest")
    theirs=none
    [ -f "$target/$mod/.claude-plugin/plugin.json" ] && theirs=$(version "$target/$mod/.claude-plugin/plugin.json")
    if [ "$theirs" != none ] && ! newer "$ours" "$theirs"; then
        if off "$target/$mod"; then
            behind=1
            echo "OFF     $mod $theirs: installed, but CLAUDE_CODE_PLUGIN_DIRS in $settings does not load it ($hint)"
        else
            echo "ok      $mod $theirs"
        fi
        continue
    fi
    behind=1
    if [ "$check" = 1 ]; then
        echo "BEHIND  $mod: installed $theirs, the repository has $ours (run tools/install-mods.sh)"
        continue
    fi
    mkdir -p "$target/$mod"
    # The engine writes .claude-plugin/types itself; everything else is replaced.
    find "$target/$mod" -mindepth 1 -maxdepth 1 ! -name .claude-plugin -exec rm -rf {} +
    cp -r "$here/claude-mods/$mod/." "$target/$mod/"
    if off "$target/$mod"; then
        echo "copied  $mod $ours (was $theirs), but CLAUDE_CODE_PLUGIN_DIRS in $settings does not load it: $hint"
    else
        echo "copied  $mod $ours (was $theirs): restart Claude Code to load it"
    fi
done
[ "$check" = 1 ] && exit $behind
exit 0

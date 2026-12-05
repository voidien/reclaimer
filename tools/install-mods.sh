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
# A mod changed in ~/.claude/mods comes back here by hand: copy it over tools/claude-mods/NAME (not its .claude-plugin/types),
# raise its version, and ship.
set -u
here=$(cd "$(dirname "$0")" && pwd)
target=${VR_MODS_DIR:-$HOME/.claude/mods}
check=0
[ "${1:-}" = "--check" ] && check=1
version() { python3 -c 'import json,sys; print(json.load(open(sys.argv[1])).get("version","0"))' "$1" 2>/dev/null || echo none; }
newer() { python3 -c 'import sys; v=lambda s:[int(p) if p.isdigit() else 0 for p in s.split(".")]; sys.exit(0 if v(sys.argv[1]) > v(sys.argv[2]) else 1)' "$1" "$2"; }
behind=0
for manifest in "$here"/claude-mods/*/.claude-plugin/plugin.json; do
    mod=$(basename "$(dirname "$(dirname "$manifest")")")
    ours=$(version "$manifest")
    theirs=none
    [ -f "$target/$mod/.claude-plugin/plugin.json" ] && theirs=$(version "$target/$mod/.claude-plugin/plugin.json")
    if [ "$theirs" != none ] && ! newer "$ours" "$theirs"; then
        echo "ok      $mod $theirs"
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
    echo "copied  $mod $ours (was $theirs): restart Claude Code to load it"
done
[ "$check" = 1 ] && exit $behind
exit 0

#!/usr/bin/env bash
# Whether the tree of HEAD has already passed tools/verify.sh, so tools/ship.sh need not run it again (owner, 2026-12-03,
# n1203s-ship-skip-verified: 19 of 22 passing verify runs in a 25-hour log were followed by a ship.sh in the same worktree that verified the
# same tree again, 88 minutes of running and 232 of queueing). Strict by design: when in doubt, the answer is "verify".
#
#   tools/verified_tree.sh record MODE BASE TREE SINCE
#                                             tools/verify.sh calls it after a passing run: MODE is "all" or "branch", BASE the merge-base it
#                                             chose its checks by, TREE the tree HEAD had when the run started on a clean work tree, SINCE
#                                             that start in nanoseconds (date +%s%N). Writes nothing unless the tree is still TREE, the whole
#                                             work tree is clean (tracked, staged and untracked files) and no tracked file was written since
#                                             SINCE: a commit made during the run, or a tools/fault.py fault put in and taken out, would
#                                             otherwise record a tree that was never the one checked.
#   tools/verified_tree.sh check [BASE]       exit 0 and one line on stdout if HEAD's tree passed, in a work tree that is clean, with every check
#                                             this run (against BASE, origin/main by default) would choose; the commit is then added to the list
#                                             tools/land.sh asks (tools/verified.sh), as a passing run would have, by tools/ship.sh or by
#                                             hand alike (harmless: the tree did pass). Exit 1 says nothing: verify.
#
# A tree passed when a run with MODE "all" did, or when the files this tree differs from BASE in are all files the passing run chose its
# checks by (its own diff from its own base, which is older than BASE when main moved: a tree that merged main in differs from main in
# fewer files, never in others unless a merge was settled by hand, and then the check says verify). SHIP_VERIFY_ALWAYS=1 makes it say verify.
set -u
cd "$(dirname "$0")/.." || exit 2
common=$(git rev-parse --git-common-dir) || exit 2
trees="$common/void-reclaimer-verified-trees"
case "${1:-}" in
record)
    usage="usage: tools/verified_tree.sh record MODE BASE TREE SINCE"
    mode=${2:?$usage} base=${3:?$usage} tree=${4:?$usage} since=${5:?$usage}
    [ "$mode" = all ] || [ "$mode" = branch ] || exit 2
    [ "$(git rev-parse 'HEAD^{tree}')" = "$tree" ] || exit 0
    [ -z "$(git status --porcelain)" ] || exit 0
    git ls-files -z | python3 -c '
import os, sys
since = int(sys.argv[1])
for name in sys.stdin.buffer.read().split(b"\0"):
    try:
        if name and os.lstat(name).st_mtime_ns >= since:
            sys.exit(1)
    except FileNotFoundError:
        sys.exit(1)
' "$since" || exit 0
    printf '%s %s %s %s\n' "$tree" "$base" "$mode" "$(date +%s)" >> "$trees"
    ;;
check)
    base=${2:-origin/main}
    [ -z "${SHIP_VERIFY_ALWAYS:-}" ] || exit 1
    [ -f "$trees" ] || exit 1
    [ -z "$(git status --porcelain)" ] || exit 1
    tree=$(git rev-parse 'HEAD^{tree}') && now=$(git rev-parse -q --verify "$base^{commit}") || exit 1
    while read -r t b mode when; do
        [ "$t" = "$tree" ] || continue
        if [ "$mode" != all ]; then
            git cat-file -e "$b^{commit}" 2>/dev/null || continue
            # Every file this tree differs from BASE in was among those the passing run saw as changed.
            extra=$(comm -13 <(git diff --name-only --no-renames "$b" "$tree" | sort -u) <(git diff --name-only --no-renames "$now" "$tree" | sort -u))
            [ -z "$extra" ] || continue
        fi
        # Own commit, as a passing run records it: land.sh reads this list.
        git rev-parse HEAD >> "$common/void-reclaimer-verified"
        echo "skipping tools/verify.sh: this tree (${tree:0:10}) already passed it here ($(( ($(date +%s) - when) / 60 )) min ago, mode $mode), and nothing has changed since (SHIP_VERIFY_ALWAYS=1 runs it anyway)"
        exit 0
    done < <(tail -n 100 "$trees")
    exit 1
    ;;
*)
    echo "usage: tools/verified_tree.sh record MODE BASE TREE SINCE | check [BASE]" >&2
    exit 2
    ;;
esac

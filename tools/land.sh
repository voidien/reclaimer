#!/usr/bin/env bash
# Merges a branch that has passed tools/verify.sh into main on the forge (origin), then moves the primary checkout and the local main
# branch to the new main.
# The full CI runs on the GitHub mirror after each code push to main (tools/ci_gh.py). Usage:
#
#   tools/land.sh BRANCH ["title" [body.md]]
#
# The merge commit reads "Merge BRANCH: title", with the body under it. That is the record a pull request kept on GitHub.
# Exit status 0 means main on the forge has the merge. A branch that has not passed tools/verify.sh (3), one that does not merge
# cleanly (1), a refused push (1) or a failed fetch before the merge (4) merges nothing. A failure after the push exits 5.
set -u
cd "$(dirname "$0")/.." || exit 2
branch=${1:?usage: tools/land.sh BRANCH [\"title\" [body.md]]}
title=${2:-$branch}
body=${3:-}
[ -z "$body" ] || [ -f "$body" ] || { echo "no file $body" >&2; exit 2; }
head=$(git rev-parse -q --verify "refs/heads/$branch^{commit}") || { echo "no local branch $branch" >&2; exit 2; }

git fetch -q origin || { echo "could not fetch origin, so nothing was merged: run it again" >&2; exit 4; }
base=$(git merge-base origin/main "$head") || { echo "$branch shares no history with main" >&2; exit 2; }
files=$(git diff --name-only "$base" "$head")
[ -n "$files" ] || { echo "$branch has nothing that main lacks" >&2; exit 2; }
# Made without a checkout, so no worktree is touched. A conflict stops here, before the check, so it is the reason given.
if ! tree=$(git merge-tree --write-tree origin/main "$head" 2>/dev/null); then
    echo "$branch does not merge cleanly with main: merge main into it first (tools/ship.sh does)" >&2
    exit 1
fi
# The full CI's count of game-code merges, read again from git against the main fetched above: main may have moved while the
# branch was checked (tools/ci_due.py --land). The tree comes back as it went in: no number is kept in any file.
counted=""
if [ -f tools/ci_due.py ]; then
    recount=$(python3 tools/ci_due.py --land "$tree" "$head" origin/main) || { echo "tools/ci_due.py --land failed, so nothing was merged" >&2; exit 1; }
    tree=$(printf '%s\n' "$recount" | sed -n 1p)
    counted=$(printf '%s\n' "$recount" | sed -n 2p)
fi
# Only docs and art can skip the check, but not the files the unit tests read (tools/rule-files.txt), nor the known issues: the list is
# built from their files, and tools/verify.sh is what fails a hand edit of it (owner, 2026-11-28).
rules=$(cat tools/rule-files.txt 2>/dev/null || echo '^$')
if [ -n "$(printf '%s\n' "$files" | grep -Ev '\.md$|^docs/|^art/' || true)$(printf '%s\n' "$files" | grep -E "$rules|^docs/known-issues" || true)" ] \
        && ! tools/verified.sh "$head"; then
    echo "$branch has not passed tools/verify.sh here: run it on this branch, or on a stack above it" >&2
    exit 3
fi

# The known-issues list, built again from the merged files: two branches that each fix an issue merge without a conflict into a list
# whose count is wrong, and main went red on it (2026-12-21).
if [ -f tools/known_issues.py ]; then
    tree=$(python3 tools/known_issues.py --land "$tree") || { echo "tools/known_issues.py --land failed, so nothing was merged" >&2; exit 1; }
fi

trailer=${CLAUDE_SESSION_URL:+$'\n\n'"Claude-Session: $CLAUDE_SESSION_URL"}
message="Merge $branch: $title"
[ -z "$body" ] || message+=$'\n\n'"$(cat "$body")"
merge=$(printf '%s%s\n' "$message" "$trailer" \
    | git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com commit-tree "$tree" -p origin/main -p "$head" -F -) \
    || { echo "could not make the merge commit, so nothing was merged" >&2; exit 1; }
# No force: if main moved since the fetch, the forge refuses the push and nothing changes.
if ! git push -q origin "$merge:refs/heads/main"; then
    echo "the push to main was refused (main moved, or the forge said no), so nothing was merged: run it again" >&2
    exit 1
fi
# Pushed branches go once merged, so the forge stays at main plus the parked ones.
if git ls-remote --exit-code -q origin "refs/heads/$branch" >/dev/null 2>&1; then
    git push -q origin --delete "$branch" || echo "branch $branch is still on origin" >&2
fi

git fetch -q origin || { echo "merged $branch as $(git rev-parse --short "$merge"), but the fetch after it failed: the primary checkout was not moved" >&2; exit 5; }
[ "$(git rev-parse origin/main)" = "$merge" ] || { echo "merged $branch, but origin/main is not that merge: look before going on" >&2; exit 5; }
# A local main left behind misleads whoever branches from it (it once fell 513 commits back): moved forward only, never back or
# aside, and not while a worktree has it checked out (git refuses that). Neither case changes the exit status.
if git rev-parse -q --verify refs/heads/main >/dev/null; then
    if ! git merge-base --is-ancestor main origin/main; then
        echo "local main has commits origin/main lacks, left where it is" >&2
    elif ! git branch -f main origin/main >/dev/null 2>&1; then
        echo "local main is checked out in a worktree, left where it is" >&2
    fi
fi
# Claude Code starts in the first worktree and loads its CLAUDE.md: a stale one means old rules.
primary=$(git worktree list --porcelain | sed -n '1s/^worktree //p')
if git -C "$primary" diff --quiet HEAD; then
    git -C "$primary" checkout -q --detach origin/main || { echo "merged, but the primary checkout did not move" >&2; exit 5; }
    echo "merged $branch as $(git rev-parse --short "$merge"); primary checkout at $(git -C "$primary" rev-parse --short HEAD)"
else
    echo "merged $branch as $(git rev-parse --short "$merge"); the primary checkout has local changes, left where it is" >&2
fi
[ -z "$counted" ] || echo "$counted"

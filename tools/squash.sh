#!/usr/bin/env bash
# Squashes this branch's own commits into one, onto its merge base with origin/main (the owner's Build it to n1211w-idea-squash-tool):
#
#   tools/squash.sh "the commit message"      (its last line should be the session line the commit rules ask for)
#
# `git reset --soft origin/main` after main moved stages a revert of every file main changed since the branch last met it; a builder's
# squash once staged 20 such files and only the diff stat caught them. Here the squash goes onto the merge base, so main's later work
# is not in the diff, and the squash is refused, with nothing changed, when the diff to that base touches a file that none of the
# branch's own commits (merges left out) changed. A merge of origin/main into the branch moves the base up to it, so the branch's own
# work is all that is left to squash. Needs a clean work tree.
set -euo pipefail
msg=${1:?a commit message}
upstream=${SQUASH_ONTO:-origin/main}
[ -z "$(git status --porcelain --untracked-files=no)" ] || { echo "squash.sh: the work tree has changes: commit or drop them first" >&2; exit 1; }
base=$(git merge-base HEAD "$upstream")
[ "$base" != "$(git rev-parse HEAD)" ] || { echo "squash.sh: no commits of this branch past $upstream" >&2; exit 1; }
own=$(git log --no-merges --format= --name-only "$base..HEAD" | sort -u | sed '/^$/d')
stray=$(git diff --name-only "$base" HEAD | sort -u | comm -23 - <(printf '%s\n' "$own"))
if [ -n "$stray" ]; then
    echo "squash.sh: refused: the diff to the merge base touches files no commit of this branch changed (a merge brought them in?):" >&2
    printf '  %s\n' $stray >&2
    exit 1
fi
count=$(git rev-list --count --no-merges "$base..HEAD")
git reset -q --soft "$base"
git commit -q -m "$msg"
echo "squashed $count commit(s) onto $(git rev-parse --short "$base"): $(git log --oneline -1)"
git diff --stat "$base" HEAD | tail -1

#!/usr/bin/env bash
# Takes the current branch to main in one step, stopping at the first thing that goes wrong:
#   commit, merge main, ./gradlew fastTest (about 5 s, before the two minutes of tools/verify.sh), tools/verify.sh, open the PR, tools/land.sh.
#
#   tools/ship.sh "commit subject" "PR title" body.md
#
# It commits under the owner's name with no model name (HANDOFF.md). $CLAUDE_SESSION_URL, if set, goes at the end of the commit and the PR.
# A merge that only conflicts in generated files is regenerated: en_us.json (the datagen cache skips a file whose hash it knows, so its line is
# removed first) and docs/recipes.md.
# Anything else stops here for a person to merge. One heavy job at a time on the desktop: don't run this beside another verify.
set -u
cd "$(dirname "$0")/.." || exit 2
[ $# -eq 3 ] && [ -f "$3" ] || { echo 'usage: tools/ship.sh "commit subject" "PR title" body.md' >&2; exit 2; }
subject=$1 title=$2 body=$3
branch=$(git branch --show-current)
[ "$branch" != "main" ] || { echo "on main: branch first" >&2; exit 2; }
trailer=${CLAUDE_SESSION_URL:+$'\n\n'"Claude-Session: $CLAUDE_SESSION_URL"}
commit() { git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com commit -q -m "$1$trailer"; }

git add -A
if [ -n "$(git diff --cached --name-only)" ]; then
    commit "$subject" || exit 1
fi
git fetch -q origin
if ! git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com merge -q --no-edit origin/main >/dev/null 2>&1; then
    lang=src/generated/resources/assets/void_reclaimer/lang/en_us.json
    recipes=docs/recipes.md
    others=$(git diff --name-only --diff-filter=U | grep -vxF -e "$lang" -e "$recipes")
    if [ -n "$others" ]; then
        echo "These need a person to merge:" >&2
        echo "$others" >&2
        exit 1
    fi
    if git diff --name-only --diff-filter=U | grep -qxF "$lang"; then
        git checkout --ours "$lang" 2>/dev/null
        grep -l "lang/en_us.json" src/generated/resources/.cache/* | head -1 | xargs -r sed -i '/lang\/en_us.json/d'
        timeout 240 ./gradlew runData -q >/dev/null 2>&1 || { echo "runData failed after the merge" >&2; exit 1; }
    fi
    if git diff --name-only --diff-filter=U | grep -qxF "$recipes"; then
        git checkout --ours "$recipes" 2>/dev/null
    fi
    python3 tools/progression.py >/dev/null
    git add -A
    commit "Merge main" || exit 1
fi
if ! ./gradlew fastTest -q >/dev/null 2>&1; then
    echo "fastTest failed: run ./gradlew fastTest to see it. Nothing was pushed." >&2
    exit 1
fi
log=build/ship-verify.log
if ! timeout 400 tools/verify.sh >"$log" 2>&1; then
    echo "tools/verify.sh failed, see $log. Nothing was pushed:" >&2
    grep -E "FAIL|failed at" "$log" | cut -c1-200 | head -8 >&2
    exit 1
fi
git push -q -u origin "$branch" 2>&1 | grep -v "^remote:" | head -3
full=$(mktemp)
{ cat "$body"; [ -z "${CLAUDE_SESSION_URL:-}" ] || printf '\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)\n\n%s\n' "$CLAUDE_SESSION_URL"; } >"$full"
url=$(gh pr create --head "$branch" --base main --title "$title" --body-file "$full" 2>&1 | tail -1)
rm -f "$full"
echo "$url"
number=${url##*/}
case "$number" in ''|*[!0-9]*) echo "No PR number in that: nothing was landed." >&2; exit 1 ;; esac
tools/land.sh "$number" 2>&1 | tail -3 | cut -c1-160

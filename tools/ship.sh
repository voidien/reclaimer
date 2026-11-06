#!/usr/bin/env bash
# Takes the current branch to main in one step, stopping at the first thing that goes wrong:
#   commit, merge main, ./gradlew fastTest (about 5 s, before the two minutes of tools/verify.sh), tools/verify.sh, tools/land.sh.
#
#   tools/ship.sh "commit subject" "merge title" body.md
#
# The forge takes no pull requests from here: the title and body go into the merge commit on main (tools/land.sh).
# It commits under the owner's name with no model name (HANDOFF.md). $CLAUDE_SESSION_URL, if set, goes at the end of the commit and the merge.
# A merge that only conflicts in generated files is regenerated: en_us.json (the datagen cache skips a file whose hash it knows, so its line is
# removed first) and docs/recipes.md.
# Anything else stops here for a person to merge. One heavy job at a time on the desktop: don't run this beside another verify.
#
# All of it is one function, so bash has read the whole script before merging main can rewrite it (bash reads a script as it runs,
# and an old branch's copy once carried on down a path main had removed). If the merge brings a newer copy, that copy takes over.
set -u

ship() {
    cd "$(dirname "$0")/.." || exit 2
    [ $# -eq 3 ] && [ -f "$3" ] || { echo 'usage: tools/ship.sh "commit subject" "merge title" body.md' >&2; exit 2; }
    # git add -A below would commit a tools/fault.py fault that a kill left in.
    [ ! -e .fault-backup.json ] || { echo "a tools/fault.py fault may still be in this checkout: run python3 tools/fault.py --restore" >&2; exit 2; }
    local subject=$1 title=$2 body=$3 branch trailer before
    branch=$(git branch --show-current)
    [ -n "$branch" ] && [ "$branch" != "main" ] || { echo "not on a branch, or on main: branch first" >&2; exit 2; }
    trailer=${CLAUDE_SESSION_URL:+$'\n\n'"Claude-Session: $CLAUDE_SESSION_URL"}
    commit() { git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com commit -q -m "$1$trailer"; }

    git add -A
    if [ -n "$(git diff --cached --name-only)" ]; then
        commit "$subject" || exit 1
    fi
    before=$(git hash-object tools/ship.sh)
    git fetch -q origin || { echo "could not fetch origin: nothing was merged or pushed" >&2; exit 4; }
    if ! git -c user.name=voidien -c user.email=99926166+voidien@users.noreply.github.com merge -q --no-edit origin/main >/dev/null 2>&1; then
        local lang=src/generated/resources/assets/void_reclaimer/lang/en_us.json recipes=docs/recipes.md others
        others=$(git diff --name-only --diff-filter=U | grep -vxF -e "$lang" -e "$recipes")
        if [ -n "$others" ]; then
            echo "These need a person to merge:" >&2
            echo "$others" >&2
            exit 1
        fi
        if git diff --name-only --diff-filter=U | grep -qxF "$lang"; then
            git checkout --ours "$lang" 2>/dev/null
            python3 tools/datagen_cache.py >/dev/null
            timeout 240 ./gradlew runData -q >/dev/null 2>&1 || { echo "runData failed after the merge" >&2; exit 1; }
        fi
        if git diff --name-only --diff-filter=U | grep -qxF "$recipes"; then
            git checkout --ours "$recipes" 2>/dev/null
        fi
        python3 tools/progression.py >/dev/null
        git add -A
        commit "Merge main" || exit 1
    fi
    if [ "$before" != "$(git hash-object tools/ship.sh)" ]; then
        echo "main has a newer tools/ship.sh: running that one" >&2
        exec bash tools/ship.sh "$subject" "$title" "$body"
    fi
    if ! ./gradlew fastTest -q >/dev/null 2>&1; then
        echo "fastTest failed: run ./gradlew fastTest to see it. Nothing was pushed." >&2
        exit 1
    fi
    local log=build/ship-verify.log
    if ! timeout 400 tools/verify.sh >"$log" 2>&1; then
        echo "tools/verify.sh failed, see $log. Nothing was pushed:" >&2
        grep -E "FAIL|failed at" "$log" | cut -c1-200 | head -8 >&2
        exit 1
    fi
    tools/land.sh "$branch" "$title" "$body"
}

ship "$@"; exit $?

#!/usr/bin/env bash
# Takes the current branch to main in one step, stopping at the first thing that goes wrong:
#   commit, read the branch's progress notes as the fold will (tools/progress_fold.py --check), merge main, ask whether the full CI is due (tools/ci_due.py, which counts from git), ./gradlew fastTest (about 5 s, before the two minutes
#   of tools/verify.sh), tools/verify.sh (skipped when this very tree already passed it), tools/land.sh, and a line saying whether the full CI is due.
#
#   tools/ship.sh "commit subject" "merge title" body.md
#   SHIP_VERIFY_TIMEOUT=1200 tools/ship.sh ...  gives tools/verify.sh longer than the 900 s it gets (it was 400 s until 2026-12-10, when 4 of
#                                     54 verifies on the Omen ran past it, the longest 752 s, and a ship lost its whole run); the limit counts
#                                     only verify's own run, not a GameTest's wait for a slot or its checkout's suite lock (0: no limit)
#   SHIP_VERIFY_ALWAYS=1 tools/ship.sh ...   runs tools/verify.sh even when the merged tree already passed it (tools/verified_tree.sh:
#                                     otherwise a clean tree that passed a verify started on it, with main unmoved, skips the second run)
#   tools/ship.sh --faults FILE "commit subject" "merge title" body.md
#                                     also runs tools/fault.py on the faults FILE lists, in the same hold, after fastTest and before
#                                     the verify (the owner's "Build it" on n1209e-idea-ship-faults-in-hold, 2026-12-09: a lane PR took 2
#                                     or 3 places in the heavy queue, faults then ship, each wait 1 to 2 hours). FILE holds fault.py's
#                                     arguments as a shell would quote them, over any number of lines, faults joined with "--" and "#"
#                                     starting a comment; a fault not caught, or one that proves nothing, stops the ship before the verify.
#                                     FILE is read before the commit, so a file that cannot be read or lists nothing stops it at once.
#                                     A first line "same-test: main aTest" names the test once (fault.py's --same-test): each fault
#                                     after it gives only its edits (n1209n-idea-faults-file-same-test).
#   tools/ship.sh --precheck "commit subject" "merge title" body.md
#                                     the checks that need no heavy lock, run outside tools/heavy.sh before a ship queues (n1209e-idea-
#                                     lane-precheck-light): commits, the note and branch checks, merges main (a conflict in en_us.json,
#                                     which needs runData, is left for the ship: the merge is undone), docs/recipes.md is not stale, and
#                                     fastTest through tools/light.sh; then it stops, pushing nothing. A merge conflict or a stale list
#                                     then costs a minute, not a place in the heavy queue.
#   SHIP_UNCLOSED_MEANT=1 tools/ship.sh ...   lets through a branch tools/closes_check.py refuses (a name shared with an approved idea by chance)
#   SHIP_LOOKS=accept tools/ship.sh ...   takes the looks the look check found changed or gone (each named on a "Looks changed:" line of
#                                     the note) into the baseline once it lands; SHIP_LOOKS=skip skips the check (the client cannot run here)
#   SHIP_FOLD=1 tools/ship.sh ...     also folds docs/progress/*.md into PROGRESS.md (tools/progress_fold.py), for a phase's last PR
#   VR_PAGE_ANSWERS=DIR tools/ship.sh ...   the Running page's answers (saved with export_answers, one ID.json a row): the near-cap warning
#                                     and the fold of SHIP_FOLD=1 count the bullets of rows answered there as answered (progress_fold.py --answers)
#                                     (the body may be one of those notes: it is copied before the fold removes it)
#   SHIP_PROGRESS_MEANT=1 tools/ship.sh ...   says a hand edit of PROGRESS.md is meant: a branch that edits it and removes no note and adds no
#                                     entry is not a fold, and is refused without this
#
# The forge takes no pull requests from here: the title and body go into the merge commit on main (tools/land.sh).
# It commits under the owner's name with no model name (CLAUDE.md, the owner's standing rules), and refuses a branch with a commit by any other address, or whose
# commits, merge title or body name a model (a Co-Authored-By line for Claude or Anthropic,
# or Claude followed by a model family's name). $CLAUDE_SESSION_URL, if set, goes at the end of the commit and the merge.
# A merge that only conflicts in generated files is regenerated: en_us.json (the datagen cache skips a file whose hash it knows, so its line is
# removed first) and docs/recipes.md.
# Anything else stops here for a person to merge. It also stops when the branch removes more than 50 lines under src/main that main's
# last 20 merges added (a squash that undoes main); SHIP_DELETIONS_MEANT=1 says the removals are meant. One heavy job at a time on the desktop: don't run this beside another verify.
#
# All of it is one function, so bash has read the whole script before merging main can rewrite it (bash reads a script as it runs,
# and an old branch's copy once carried on down a path main had removed). If the merge brings a newer copy, that copy takes over.
set -u

ship() {
    cd "$(dirname "$0")/.." || exit 2
    local faults="" fault_args=() want_faults=0 precheck=0
    while [ $# -gt 3 ]; do
        case "$1" in
            --faults) want_faults=1; faults=${2:-}; shift 2 2>/dev/null || shift $# ;;
            --precheck) precheck=1; shift ;;
            *) break ;;
        esac
    done
    [ $# -eq 3 ] && [ -f "$3" ] || { echo 'usage: tools/ship.sh [--precheck] [--faults FILE] "commit subject" "merge title" body.md' >&2; exit 2; }
    if [ "$want_faults" = 1 ]; then
        # fault.py's arguments, split as a shell would, through a file: a NUL cannot sit in a shell variable.
        local split_to
        split_to=$(mktemp) || exit 2
        # A first line "same-test: TARGET" names the test once for every fault below it (fault.py's --same-test; the owner's "Build it"
        # on n1209n-idea-faults-file-same-test), so each fault line holds only its edits.
        # tools/fault.py --file reads a faults file the same way (file_args): keep the two the same.
        if ! python3 -c '
import re, shlex, sys
lines = open(sys.argv[1]).read().split("\n")
for i, line in enumerate(lines):
    if line.strip() and not line.lstrip().startswith("#"):
        head = re.match(r"\s*same-test:\s*(.*\S)\s*$", line)
        if head:
            # A target written in quotes, as a fault line names its own, is read as one: its quotes are not part of it.
            lines[i] = "--same-test " + shlex.quote(" ".join(shlex.split(head.group(1))))
        break
sys.stdout.write("".join(w + "\0" for w in shlex.split("\n".join(lines), comments=True)))' "$faults" > "$split_to" 2>/dev/null; then
            rm -f "$split_to"
            echo "tools/ship.sh: cannot read the faults in '$faults' (no such file, or a quote left open). Nothing was committed." >&2
            exit 2
        fi
        mapfile -d '' -t fault_args < "$split_to"
        rm -f "$split_to"
        [ "${#fault_args[@]}" -gt 0 ] || { echo "tools/ship.sh: '$faults' lists no faults. Nothing was committed." >&2; exit 2; }
        # tools/fault.py --check reads the file as the run will, runs nothing and takes no lock (n1215m-da-fault-check): a fault whose
        # old text is not in its file once is refused here, not after fastTest in the heavy hold. A fault line with no "--" before it
        # runs as one fault with the one before (two fault checks of a stretch proved half of what they meant that way, 2026-12-10):
        # a warning only, for one fault may well span lines.
        local checked cstatus=0
        checked=$(python3 tools/fault.py --check --file "$faults" 2>&1) || cstatus=$?
        if [ "$cstatus" = 2 ]; then
            printf '%s\n' "$checked" | tail -8 >&2
            echo "tools/ship.sh: a fault in '$faults' cannot go in (above). Nothing was committed." >&2
            exit 2
        elif [ "$cstatus" != 0 ]; then
            printf '%s\n' "$checked" | grep -F 'no "--"' | head -8 | sed 's/^/tools\/ship.sh: warning: /' >&2
        fi
    fi
    # git add -A below would commit a tools/fault.py fault that a kill left in.
    [ ! -e .fault-backup.json ] && [ ! -e .fault-generated ] || { echo "a tools/fault.py fault may still be in this checkout: run python3 tools/fault.py --restore" >&2; exit 2; }
    local subject=$1 title=$2 body=$3 branch trailer before
    branch=$(git branch --show-current)
    [ -n "$branch" ] && [ "$branch" != "main" ] || { echo "not on a branch, or on main: branch first" >&2; exit 2; }
    trailer=${CLAUDE_SESSION_URL:+$'\n\n'"Claude-Session: $CLAUDE_SESSION_URL"}
    # Every commit that reaches main carries the owner's noreply address and no other (owner, 2026-11-13: a personal address once
    # reached main through a commit made with a machine's own git identity).
    local me=99926166+voidien@users.noreply.github.com
    commit() { git -c user.name=voidien -c user.email="$me" commit -q -m "$1$trailer"; }

    # A branch that builds an approved idea names it on a "Closes: ID" line, so the fold takes the idea off the list when it lands
    # (owner, 2026-11-23, n1123n-fold-strikes-approved). It was a warning after the whole run, and three branches of 2026-12-15 landed
    # without the line (75055ed22): now it refuses here, before the commit, reading the notes as the work tree holds them, and
    # tools/heavy.sh asks it before a ship takes a ticket (the owner's "Build it" on n1216b-idea-ship-closes-refuse). How it decides:
    # tools/closes_check.py. SHIP_UNCLOSED_MEANT=1 lets through a branch that only shares a name with an idea.
    if [ -f tools/closes_check.py ] && ! python3 tools/closes_check.py; then
        exit 1
    fi
    git add -A
    if [ -n "$(git diff --cached --name-only)" ]; then
        commit "$subject" || exit 1
    fi
    before=$(git hash-object tools/ship.sh)
    git fetch -q origin || { echo "could not fetch origin: nothing was merged or pushed" >&2; exit 4; }
    # The merge driver .gitattributes names for the debug-tools backlog (n1209m-idea-backlog-merge-union); git falls back to its own merge without it.
    git config merge.lines.driver "python3 tools/merge_lines.py %O %A %B"
    local strangers
    strangers=$(git log --format='%h %ae %ce' origin/main..HEAD | awk -v me="$me" '$2 != me || $3 != me')
    if [ -n "$strangers" ]; then
        echo "These commits on the branch carry an author or committer address other than $me:" >&2
        printf '%s\n' "$strangers" | head -8 >&2
        echo "Set it here (git config user.email $me) and rewrite them:" >&2
        echo "  git -c user.email=$me rebase -q --exec 'git commit -q --amend --no-edit --reset-author' \$(git merge-base origin/main HEAD)" >&2
        echo "Nothing was merged or pushed." >&2
        exit 1
    fi
    # No model's name in a commit or the merge (CLAUDE.md, the owner's standing rules, "Docs"; i135: a handoff once copied the harness's attribution reminder,
    # whose Co-Authored-By line names the model, and the next session followed it). Claude-Session lines are fine.
    local named c
    named=$( {
        for c in $(git rev-list origin/main..HEAD); do git log -1 --format=%B "$c" | sed "s/^/${c:0:8}: /"; done
        printf 'title: %s\n' "$title"
        sed 's/^/body: /' "$body"
    } | grep -iE '^[^ ]+ co-authored-by:.*(claude|anthropic)|\bclaude (opus|sonnet|haiku|fable)\b' | cut -c1-160)
    if [ -n "$named" ]; then
        echo "These lines name a model (CLAUDE.md, the owner's standing rules, "Docs": no model names in commits, PRs or code):" >&2
        printf '%s\n' "$named" | head -8 >&2
        echo "Take them out of the body, or reword the commits (git rebase with 'reword', or git commit --amend for the last)." >&2
        echo "Nothing was merged or pushed." >&2
        exit 1
    fi
    # No half-done commit reaches main (n1215m-da-ship-no-wip): three "WIP:" commits did on 2026-12-15, from a branch landed unsquashed.
    # A branch commit whose subject starts "WIP", "fixup!" or "squash!" stops the ship; merges are not read.
    local unfinished
    unfinished=$(git log --no-merges --format='%h %s' origin/main..HEAD | grep -iE '^[0-9a-f]+ (wip\b|fixup!|squash!)' | head -8 | cut -c1-160)
    if [ -n "$unfinished" ]; then
        echo "These commits on the branch are marked unfinished:" >&2
        printf '%s\n' "$unfinished" >&2
        echo "Squash them (git reset --soft \$(git merge-base origin/main HEAD), read git diff --cached --stat for stray deletions, then git commit) or reword them." >&2
        echo "Nothing was merged or pushed." >&2
        exit 1
    fi
    # Player text is looked at in the client before the stretch ends (owner, 2026-11-16, b1116-client-look): a branch that adds some
    # (en_us.json, or a lang provider before runData) and whose progress note says neither "Client look:" nor "Not seen in a client:"
    # is warned, not stopped.
    local said notes
    said=$(git diff origin/main...HEAD -- '*lang/en_us.json' '*LangProvider*.java' | grep -c '^+[^+]' || true)
    if [ "$said" -gt 0 ]; then
        notes=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md')
        if [ -z "$notes" ] || ! grep -qE 'Client look:|Not seen in a client:' $notes; then
            echo "warning: this branch adds player text ($said lines) and its progress note has no 'Client look:' or 'Not seen in a client:' line: look at it in the test client before the stretch ends (CLAUDE.md, the owner's standing rules, \"Tests\")." >&2
        fi
    fi
    # A note is a handoff (owner, 2026-12-07, n1207a-workflow-tools: "a handoff check beside its note checks"): each note the branch adds or
    # changes says what changed (a bullet), what was tested, what is not known yet, and gives a ref (a row id, a commit, a `slug`). Warned, not stopped.
    local hn hmiss
    for hn in $(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md'); do
        case "$hn" in */README.md) continue ;; esac
        [ -f "$hn" ] || continue
        hmiss=""
        grep -qE '^[-*] ' "$hn" || hmiss="$hmiss, what changed (a '- ' bullet)"
        grep -qE 'Tests?:|Seen to fail|fault\.py|GameTest|[Uu]nit test' "$hn" || hmiss="$hmiss, what was tested ('Tests:' or 'Seen to fail')"
        grep -qE 'Known issues?|Not seen|Client look:|[Uu]nverified|Left:|Not reproduced|Not checked' "$hn" || hmiss="$hmiss, what is not known yet ('Known issues:', 'Not seen in a client:', 'Left:')"
        grep -qE '\b[nt][0-9]{4}[a-z]+-[a-z0-9-]+|\bi[0-9]{3,}\b|\b[0-9a-f]{9,40}\b|`[a-z0-9]+(-[a-z0-9]+)+`' "$hn" || hmiss="$hmiss, a ref (a row id, a commit or a \`slug\`)"
        if [ -n "$hmiss" ]; then
            echo "warning: the handoff in $hn lacks ${hmiss#, } (docs/progress/README.md, \"A note is a handoff\")." >&2
        fi
    done
    # The merge title opens with a word Mission Control's section map knows, so the page puts the merge in its section (owner, 2026-12-04,
    # n1204q-da-ship-area-word-1; Mission Control round 3, idea 1). The text before the first comma or colon, after any "SLUG: ", goes to
    # tools/mission/sections.py --area-word, read from this branch (sections.py ignores 'PR 6', 'Phase 5', 'part 2' and 'step 3'). A kind
    # word (Docs, Tools, Tests, a CI record, fold), an area word and a title opening (sections.json's title_openings) are quiet; so are a missing or broken sections.json or sections.py
    # and an empty title. Otherwise one line names the nearest three area words. Warned, never stopped.
    if [ -f tools/mission/sections.py ] && [ -f tools/mission/sections.json ]; then
        local opening found
        opening=$(printf '%s' "$title" | sed -E 's/^[a-z0-9][a-z0-9._]*(-[a-z0-9._]+)+:[[:space:]]+//; s/^[a-z0-9][a-z0-9._]*(-[a-z0-9._]+)+:[[:space:]]+//; s/[,:].*//; s/^[[:space:]]+//; s/[[:space:]]+$//')
        if [ -n "$opening" ] && found=$(python3 tools/mission/sections.py --area-word "$opening" 2>/dev/null); then
            if [ "$(printf '%s\n' "$found" | head -1)" = "none" ]; then
                echo "warning: the merge title opens with \"$opening\", which names no Mission Control section, so the page cannot place the merge. Open it with an area word, nearest: $(printf '%s\n' "$found" | sed -n 's/^nearest: //p') (tools/mission/sections.json)." >&2
            fi
        fi
    fi
    # A rule addons rely on, reworded, can leave its old words in another doc (owner, 2026-12-03, n1203s-i-ship-old-wording: escape-veto-high's
    # reviewer found two copies of "highest priority" the builder missed). The note names the retired words ('Old wording: "..."; "..."'),
    # tools/old_wording.py names each copy left in docs/design/, docs/*.md and the api/ javadocs, and hints when extension-points.md or an
    # api/ javadoc is reworded with no such line. Warned, never stopped.
    if [ -f tools/old_wording.py ]; then
        python3 tools/old_wording.py origin/main >&2 || true
    fi
    # A HUD, hold or screen build is looked at in the test client before it lands (owner, 2026-11-26, t1126a-client-look-first): two builds
    # of 2026-11-25 passed every pure-logic test and fastTest with a bug in their client or server glue that only a client showed (one read
    # the vanilla input a flying body has cleared every tick, the other counted a body's empty locked slots as room). A branch that changes
    # client/hud, client/hold or client/screen code, or adds a displayClientMessage, needs a progress note with a "Client look:" line, so a
    # note that says only "Not seen in a client:" (or has neither) stops the ship. SHIP_UNSEEN_MEANT=1 lets one through, for a change that
    # shows nothing (a tidy-up, a name moved).
    if [ -z "${SHIP_UNSEEN_MEANT:-}" ]; then
        local seen_files said_bar looks
        seen_files=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'src/main/java/*/client/hud/*.java' 'src/main/java/*/client/hold/*.java' 'src/main/java/*/client/screen/*.java' || true)
        said_bar=$(git diff -U0 origin/main...HEAD -- 'src/main/java/*.java' | grep -c '^+[^+].*displayClientMessage' || true)
        if [ -n "$seen_files" ] || [ "$said_bar" -gt 0 ]; then
            notes=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md' | grep -v '/README\.md$' || true)
            looks=0
            if [ -n "$notes" ]; then
                looks=$(grep -cE 'Client look:' $notes | awk -F: '{n += $NF} END {print n + 0}')
            fi
            if [ "$looks" -eq 0 ]; then
                echo "This branch changes what a player sees on the HUD, a hold line or a screen ($(printf '%s\n' $seen_files | head -3 | tr '\n' ' ')$said_bar action bar line(s)), and its progress note has no 'Client look:' line." >&2
                echo "Look at it in the test client first (CLAUDE.md, the owner's standing rules, \"Tests\"; the client-test skill) and write what was seen in the note as 'Client look: ...'; 'Not seen in a client:' is for a change with nothing to see." >&2
                echo "A change that shows nothing (a tidy-up, a moved name) ships with SHIP_UNSEEN_MEANT=1. The commit was made; nothing was merged or pushed." >&2
                exit 1
            fi
        fi
    fi
    # Every merge that touches the mods is one the owner sees (owner, 2026-11-28): its note names the row put on the Running Decisions
    # page for it, in the section "Decided alone, yours to undo", as "Mods row: ROW-ID", with one line on what changed.
    if [ -n "$(git diff --name-only origin/main...HEAD -- tools/claude-mods/)" ]; then
        notes=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md' | grep -v '/README\.md$' || true)
        if [ -z "$notes" ] || ! grep -qE '^Mods row: [nt][0-9]{4}[a-z]-da-[a-z0-9-]+' $notes; then
            echo "This branch changes tools/claude-mods/, and its progress note has no 'Mods row: ROW-ID' line." >&2
            echo "Put a row on the Running Decisions page (\"Decided alone, yours to undo\", one line on what changed; the decision-page skill) and name it in the note." >&2
            echo "The commit was made; nothing was merged or pushed." >&2
            exit 1
        fi
    fi
    # A note's headings are read now, as the fold will read them, not hours or days later at the fold (owner, 2026-11-19,
    # n1119o-notes-at-ship): a note the fold would refuse stops the ship.
    notes=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md' | grep -v '/README\.md$' || true)
    if [ -n "$notes" ] && ! python3 tools/progress_fold.py --check $notes; then
        echo "Fix the note's headings (docs/progress/README.md) and ship again. The commit was made; nothing was merged or pushed." >&2
        exit 1
    fi
    # Only the fold writes PROGRESS.md (CLAUDE.md, the owner's standing rules, "Docs"; owner's rule, idea t1122d-ship-guards-progress): a hand edit of a folded entry once
    # passed every check and was flagged only afterwards by a hook one session runs. A fold shows in the branch's diff by the notes it removes,
    # or by an entry it adds (a note copied in and folded in the same branch leaves no removed file), or SHIP_FOLD=1 says it is one.
    if [ -z "${SHIP_PROGRESS_MEANT:-}" ] && [ -z "${SHIP_FOLD:-}" ] && [ -n "$(git diff --name-only origin/main...HEAD -- PROGRESS.md)" ]; then
        local folded entry
        folded=$(git diff --name-only --diff-filter=D origin/main...HEAD -- 'docs/progress/*.md' | grep -v '/README\.md$' || true)
        entry=$(git diff -U0 origin/main...HEAD -- PROGRESS.md | grep -E '^\+## .*\(20[0-9]{2}-[0-9]{2}-[0-9]{2}, `[A-Za-z0-9_-]+`\)' || true)
        if [ -z "$folded" ] && [ -z "$entry" ]; then
            echo "This branch edits PROGRESS.md and is not a fold: only python3 tools/progress_fold.py writes it, from the notes in docs/progress" >&2
            echo "(CLAUDE.md, the owner's standing rules, \"Docs\"). Put the news in docs/progress/<slug>.md instead (a client look that came after a merge too: its own note)," >&2
            echo "or fold the notes in this branch, which removes them. If a hand edit is meant (pruning the owner's lists, say), run it again" >&2
            echo "with SHIP_PROGRESS_MEANT=1. The commit was made; nothing was merged or pushed." >&2
            exit 1
        fi
    fi
    # A squash onto the wrong commit once put an older tree on a branch: every check passed and the merge took a landed change
    # back out of main. So count the lines under src/main this branch removes that main's last 20 merges added to the same file.
    if [ -z "${SHIP_DELETIONS_MEANT:-}" ]; then
        local base since undone
        base=$(git merge-base origin/main HEAD)
        since=$(git rev-list --first-parent -n 1 --skip=20 "$base")
        [ -n "$since" ] || since=$(git rev-list --max-parents=0 "$base" | tail -1)
        changed() {
            git diff --no-prefix --no-renames -U0 "$2" "$3" -- src/main | awk -v sign="$1" '
                /^diff --git /{hunk = 0; next}
                /^@@/{hunk = 1; next}
                !hunk {if (sign == "-" && /^--- /) file = substr($0, 5); if (sign == "+" && /^\+\+\+ /) file = substr($0, 5); next}
                substr($0, 1, 1) == sign {line = substr($0, 2); gsub(/^[ \t]+|[ \t]+$/, "", line); if (length(line) >= 4) print file "\t" line}' | sort
        }
        undone=$(comm -12 <(changed - "$base" HEAD) <(changed + "$since" "$base"))
        if [ "$(printf '%s' "$undone" | grep -c .)" -gt 50 ]; then
            echo "This branch removes $(printf '%s\n' "$undone" | grep -c .) lines under src/main that main's last 20 merges added:" >&2
            printf '%s\n' "$undone" | cut -f1 | uniq -c | sort -rn | head -8 >&2
            echo "If the branch holds an older tree (a squash onto the wrong commit), rebuild it from main. If the removals are meant," >&2
            echo "run it again with SHIP_DELETIONS_MEANT=1. The commit was made; nothing was merged or pushed." >&2
            exit 1
        fi
    fi
    # docs/known-issues.md is built from docs/known-issues/, a file per issue (tools/known_issues.py; owner, 2026-11-28), and a merge
    # that stops on it is settled by building it again, which would drop a hand edit of the list: so a branch whose list is not what
    # its files make stops here, before the merge.
    local issues=docs/known-issues.md
    if [ -f tools/known_issues.py ]; then
        local split
        split=$(git merge-base origin/main HEAD)
        if ! python3 tools/known_issues.py --check 2>/dev/null; then
            if git diff --quiet "$split" HEAD -- "$issues"; then
                # The branch changed only the files: build the list for it.
                python3 tools/known_issues.py || { echo "The commit was made; nothing was merged or pushed." >&2; exit 1; }
                git add "$issues"
                commit "Build docs/known-issues.md from docs/known-issues/" || exit 1
            else
                python3 tools/known_issues.py --check
                echo "Put the change in docs/known-issues/ (a file per issue; a fix deletes the issue's file), run python3 tools/known_issues.py" >&2
                echo "and ship again. The commit was made; nothing was merged or pushed." >&2
                exit 1
            fi
        fi
        # Main's copy is dropped at the merge for one built from the merged files, which is right only while main's list is what main's
        # own files make. A main from before the split that has changed its list since, or a hand edit that reached main, would be lost.
        local main_built=1 tmp
        if git cat-file -e origin/main:tools/known_issues.py 2>/dev/null; then
            tmp=$(mktemp -d)
            if git archive origin/main tools/known_issues.py docs/known-issues docs/known-issues.md | tar -x -C "$tmp" 2>/dev/null; then
                python3 "$tmp/tools/known_issues.py" --check 2>/dev/null || main_built=0
            else
                main_built=0
            fi
            rm -rf "$tmp"
        elif ! git diff --quiet "$split" origin/main -- "$issues"; then
            main_built=0
        fi
        if [ "$main_built" = 0 ]; then
            echo "main's docs/known-issues.md is not what main's docs/known-issues/ makes (or main changed it before the split reached it)," >&2
            echo "so merging would lose that change: merge main by hand, move its change into the issue's file, run python3" >&2
            echo "tools/known_issues.py and ship again. The commit was made; nothing was merged or pushed." >&2
            exit 1
        fi
    fi
    if ! git -c user.name=voidien -c user.email="$me" merge -q --no-edit origin/main >/dev/null 2>&1; then
        local lang=src/generated/resources/assets/void_reclaimer/lang/en_us.json recipes=docs/recipes.md others
        others=$(git diff --name-only --diff-filter=U | grep -vxF -e "$lang" -e "$recipes" -e "$issues")
        if [ -n "$others" ]; then
            echo "These need a person to merge:" >&2
            echo "$others" >&2
            exit 1
        fi
        if [ "$precheck" = 1 ] && git diff --name-only --diff-filter=U | grep -qxF "$lang"; then
            # runData is a heavy job: the ship settles this conflict in its hold, and the precheck checks the branch without main.
            git merge --abort
            echo "precheck: $lang conflicts with main, which the heavy ship settles with runData; checking the branch without main merged" >&2
        elif git diff --name-only --diff-filter=U | grep -qxF "$lang"; then
            git checkout --ours "$lang" 2>/dev/null
            python3 tools/datagen_cache.py >/dev/null
            timeout 240 ./gradlew runData -q >/dev/null 2>&1 || { echo "runData failed after the merge" >&2; exit 1; }
        fi
        if git diff --name-only --diff-filter=U | grep -qxF "$recipes"; then
            git checkout --ours "$recipes" 2>/dev/null
        fi
        if git diff --name-only --diff-filter=U | grep -qxF "$issues"; then
            git checkout --ours "$issues" 2>/dev/null
        fi
        if [ -n "$(git diff --name-only --diff-filter=U)" ] || [ -f "$(git rev-parse --git-path MERGE_HEAD)" ]; then
            python3 tools/progression.py >/dev/null
            git add -A
            commit "Merge main" || exit 1
        fi
    fi
    # The list is built again from the merged files: where the merge stopped on it, this branch's copy was kept above, and a merge git
    # made alone places each side's lines by their text, not by the build's order.
    if [ -f tools/known_issues.py ] && ! python3 tools/known_issues.py --check 2>/dev/null; then
        python3 tools/known_issues.py || { echo "tools/known_issues.py failed after merging main. Nothing was pushed." >&2; exit 1; }
        git add "$issues"
        commit "Build docs/known-issues.md again after merging main" || exit 1
    fi
    if [ "$before" != "$(git hash-object tools/ship.sh)" ]; then
        echo "main has a newer tools/ship.sh: running that one" >&2
        exec bash tools/ship.sh $([ "$precheck" = 0 ] || echo --precheck) ${faults:+--faults "$faults"} "$subject" "$title" "$body"
    fi
    # --precheck (the owner's "Build it" on n1209e-idea-lane-precheck-light, 2026-12-09): what needs no heavy lock, then stop. Run on its
    # own, outside tools/heavy.sh: the recipe list read as verify reads it, and fastTest through tools/light.sh (bare when a heavy job
    # already holds this run, as it would wait on itself).
    if [ "$precheck" = 1 ]; then
        if [ -f tools/progression.py ] && ! python3 tools/progression.py --check >/dev/null 2>&1; then
            echo "precheck: docs/recipes.md is stale after merging main: run python3 tools/progression.py, commit it and check again. Nothing was pushed." >&2
            exit 1
        fi
        local fast=(./gradlew fastTest -q)
        [ -n "${VR_HEAVY_HELD:-}" ] || [ ! -x tools/light.sh ] || fast=(tools/light.sh ./gradlew fastTest -q)
        if ! "${fast[@]}" >/dev/null 2>&1; then
            echo "precheck: fastTest failed: run ./gradlew fastTest to see it. Nothing was pushed." >&2
            exit 1
        fi
        echo "precheck passed: merged main, the recipe list and fastTest; ship with tools/heavy.sh tools/ship.sh${faults:+ --faults $faults} ... (nothing was pushed)"
        return 0
    fi
    # PROGRESS.md's two lists grow note by note, and their caps (ContextSizeTest) showed only at the fold, which then refuses (the
    # owner, 2026-12-03, n1203s-i-ship-pending-warn). Read after main is merged in, with every note waiting: a list the fold would leave
    # within 1,000 characters of its cap, or over it, is warned about in a line naming this branch's share and what clears it. Warned,
    # never stopped: while a list stands over its cap every branch gets the line.
    # The Running page keeps its newer answers, not docs/history: given them in VR_PAGE_ANSWERS, the warning and the fold below count
    # the bullets of rows answered there as moved out (n1203s-da-fold-reads-page-answers).
    local page=()
    if [ -n "${VR_PAGE_ANSWERS:-}" ]; then
        if [ -d "$VR_PAGE_ANSWERS" ]; then
            page=(--answers "$VR_PAGE_ANSWERS")
        else
            echo "warning: VR_PAGE_ANSWERS=$VR_PAGE_ANSWERS is not a folder: the fold's sizes count the archive's answers alone" >&2
        fi
    fi
    if [ -f tools/progress_fold.py ] && [ -f PROGRESS.md ]; then
        notes=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md' | grep -v '/README\.md$' || true)
        python3 tools/progress_fold.py --near-cap $notes ${page[@]+"${page[@]}"} >&2 || true
    fi
    # Whether the full CI is due once this lands (owner, 2026-11-12: only game code counts; a saved-data, chunk or restart-test
    # change makes it due soon). Asked here, after main is merged in; the count is read from git, so nothing is written and a
    # ship run again counts once. The line is said again after the landing.
    local due=""
    if [ -f tools/ci_due.py ] && [ -f HANDOFF.md ]; then
        due=$(python3 tools/ci_due.py origin/main) || { echo "tools/ci_due.py failed. Nothing was pushed." >&2; exit 1; }
    fi
    # A phase's last code PR carries the fold of the notes (SHIP_FOLD=1), with no docs-only PR after it. It folds here, after main
    # is merged in, so it writes onto main's PROGRESS.md and cannot conflict with it.
    if [ -n "${SHIP_FOLD:-}" ]; then
        # The body may be one of the notes the fold removes (docs/progress/<slug>.md): tools/land.sh reads a copy kept outside the tree.
        local kept
        kept=$(mktemp) && cp "$body" "$kept" || { echo "could not copy $body. Nothing was pushed." >&2; exit 1; }
        # The path is written into the trap now: kept is local, and gone by the time the script exits.
        trap "rm -f '$kept'" EXIT
        body=$kept
        python3 tools/progress_fold.py ${page[@]+"${page[@]}"} >/dev/null || { echo "the fold failed: run python3 tools/progress_fold.py to see it. Nothing was pushed." >&2; exit 1; }
        git add -A
        if [ -n "$(git diff --cached --name-only)" ]; then
            commit "Fold the progress notes" || exit 1
        fi
        # The checks below run this script's own test, which must not inherit the request.
        unset SHIP_FOLD
    fi
    if ! ./gradlew fastTest -q >/dev/null 2>&1; then
        echo "fastTest failed: run ./gradlew fastTest to see it. Nothing was pushed." >&2
        exit 1
    fi
    # The faults of --faults, in this same hold, before the verify (n1209e-idea-ship-faults-in-hold). fault.py puts every file back
    # whatever happens; its status is the worst of its faults: 0 all caught, 3 one proved nothing, 1 one not caught.
    if [ "${#fault_args[@]}" -gt 0 ]; then
        local flog=build/ship-faults.log fstatus=0
        mkdir -p build
        python3 tools/fault.py "${fault_args[@]}" > "$flog" 2>&1 || fstatus=$?
        if [ "$fstatus" -ne 0 ]; then
            echo "tools/fault.py: a fault was not caught or proved nothing (status $fstatus), see $flog. Nothing was pushed:" >&2
            grep -v '^[[:space:]]*$' "$flog" | cut -c1-200 | tail -8 >&2
            exit 1
        fi
        echo "faults: $(grep -v '^[[:space:]]*$' "$flog" | tail -1 | cut -c1-160) (log: $flog)" >&2
    fi
    # The limit is read first, so a bad one stops a ship that would skip verify too.
    local limit=${SHIP_VERIFY_TIMEOUT:-900} status=0 seconds unit
    if [[ "$limit" =~ ^([0-9]+)([smhd]?)$ ]]; then
        case "${BASH_REMATCH[2]}" in m) unit=60 ;; h) unit=3600 ;; d) unit=86400 ;; *) unit=1 ;; esac
        seconds=$((10#${BASH_REMATCH[1]} * unit))
    else
        echo "SHIP_VERIFY_TIMEOUT=$limit is not a whole number of seconds (or of minutes, hours or days with m, h or d). Nothing was pushed." >&2
        exit 1
    fi
    # A tree that already passed tools/verify.sh is not checked again (owner, 2026-12-03, n1203s-ship-skip-verified): most ships ran right
    # after a passing verify of this very tree, and the second run cost an hour a day. tools/verified_tree.sh says so only for a clean tree
    # whose checks are the ones the passing run chose, and records the commit as a passing run does; after merging main in, a main that
    # moved gives another tree and verify runs. Anything else: verify, as before (SHIP_VERIFY_ALWAYS=1 forces it).
    local skipped
    if [ -f tools/verified_tree.sh ] && skipped=$(bash tools/verified_tree.sh check origin/main); then
        echo "$skipped" >&2
    else
        # The limit counts only tools/verify.sh's own run (the owner's "Build it" on n1203s-i-ship-verify-timeout, 2026-12-03). A second in
        # which one of its checks waits for a lock is left out: tools/gametest.sh leaves a file in $VR_WAIT_DIR while it waits for its
        # checkout's suite lock or one of the machine's GameTest slots. The waits are held to the limit too, so a wait that never ends still
        # ends the run. The stop is timeout's own (SIGALRM is its alarm): the same status 124 and the same kill of verify's whole process
        # group as when timeout's clock runs out; that clock stays, at twice the limit and a minute, should the watch below die. The wait for
        # the heavy lock was never in it: tools/heavy.sh starts this script once it holds the lock. 0 is no limit, as timeout reads it.
        local log=build/ship-verify.log waits=$PWD/build/ship-verify-waits
        clock() { # pid seconds waits: sends the pid SIGALRM once its own run, or its waits, reach the seconds
            local own=0 waited=0 now last=${EPOCHREALTIME/[.,]/} cap=$(($2 * 1000000))
            while kill -0 "$1" 2>/dev/null; do
                sleep 0.2
                now=${EPOCHREALTIME/[.,]/}
                if compgen -G "$3/*" >/dev/null; then waited=$((waited + now - last)); else own=$((own + now - last)); fi
                last=$now
                if [ "$own" -ge "$cap" ] || [ "$waited" -ge "$cap" ]; then
                    echo "$((own / 1000000)) $((waited / 1000000))" > "$3.stopped"
                    kill -ALRM "$1" 2>/dev/null
                    return
                fi
            done
        }
        rm -rf "$waits" "$waits.stopped"
        mkdir -p "$waits"
        local verify watch="" own=0 waited=0
        VR_WAIT_DIR=$waits timeout "$((seconds > 0 ? 2 * seconds + 60 : 0))" tools/verify.sh >"$log" 2>&1 &
        verify=$!
        if [ "$seconds" -gt 0 ]; then
            clock "$verify" "$seconds" "$waits" &
            watch=$!
        fi
        wait "$verify" || status=$?
        [ -z "$watch" ] || { kill "$watch" 2>/dev/null; wait "$watch" 2>/dev/null; }
        [ ! -f "$waits.stopped" ] || read -r own waited < "$waits.stopped"
        rm -rf "$waits" "$waits.stopped"
        if [ "$status" -eq 124 ] && [ "$waited" -ge "$seconds" ] && [ "$seconds" -gt 0 ]; then
            echo "tools/verify.sh was stopped after waiting $waited s for a GameTest slot or its checkout's suite lock, which its $seconds s do not count (another run holds them: tools/heavy.sh --queue, tools/stretch-status.sh). Nothing was pushed." >&2
            exit 1
        fi
        if [ "$status" -eq 124 ]; then
            echo "tools/verify.sh was stopped after $seconds s with nothing failed yet (SHIP_VERIFY_TIMEOUT=N gives it longer$([ "$waited" -eq 0 ] || echo "; another $waited s it waited for a lock were not counted")). Nothing was pushed." >&2
            exit 1
        fi
        if [ "$status" -ne 0 ]; then
            echo "tools/verify.sh failed, see $log. Nothing was pushed:" >&2
            grep -E "FAIL|failed at" "$log" | cut -c1-200 | head -8 >&2
            exit 1
        fi
    fi
    # The look guard (the owner's "Build it" on n1216b-idea-look-guard, 2026-12-16): a merge that touches client rendering or assets
    # (tools/look_guard.py due: src/main/java/**/client/**, src/main/resources/assets/**) runs tools/client-test/look-regress.sh check
    # here, after the verify and before the landing, in this same hold (tools/heavy.sh makes such a ship a whole-machine job). A look
    # changed or gone stops it; SHIP_LOOKS=accept takes the changes when the note's "Looks changed:" lines name each one. Once it lands
    # the baseline moves on (new looks, and accepted ones; a look found the same keeps its picture). The result is kept by the tree of
    # src/, so a ship run again on the same code (a stack's top, or after an accept line was added) does not shoot again.
    # SHIP_LOOKS=skip skips it (the client cannot run here); a machine with no baseline only warns.
    local look_mode="" look_dir=${LOOK_REGRESS_DIR:-$HOME/Projects/reclaimer-audit/look-baselines} look_cache=build/look-guard look_files
    if [ -f tools/look_guard.py ] && [ -f tools/client-test/look-regress.sh ] && look_files=$(python3 -B tools/look_guard.py due origin/main); then
        local look_list
        look_list="$(printf '%s\n' "$look_files" | head -3 | tr '\n' ' ')$([ "$(printf '%s\n' "$look_files" | wc -l)" -le 3 ] || echo '...')"
        if [ "${SHIP_LOOKS:-}" = skip ]; then
            echo "warning: SHIP_LOOKS=skip: this branch touches client rendering or assets ($look_list) and its looks were not checked; the next check may show its changes" >&2
        elif [ ! -f "$look_dir/manifest.json" ]; then
            echo "warning: this branch touches client rendering or assets ($look_list), but $look_dir holds no look baseline, so the look check is skipped (record one: tools/heavy.sh tools/client-test/look-regress.sh record)" >&2
        else
            local look_key look_status=0 look_only=()
            # A branch whose client files are all listed screens shoots only their looks (n1219b-idea-look-narrow; tools/look_guard.py narrow).
            mapfile -t look_only < <(python3 -B tools/look_guard.py narrow origin/main || true)
            # The key is the src/ tree and the look tools' own: a fix to the look check (look-gui-scale, 2026-12-19) must not reuse a result it made wrong.
            look_key=$(git rev-parse HEAD:src 2>/dev/null) && look_key="$look_key $(git rev-parse HEAD:tools/client-test 2>/dev/null)${look_only[*]:+ only ${look_only[*]}}"
            mkdir -p "$look_cache"
            if [ -n "$look_key" ] && [ "$(cat "$look_cache/key" 2>/dev/null)" = "$look_key" ] && [ -f "$look_cache/status" ]; then
                look_status=$(cat "$look_cache/status")
                echo "look check: this src/ was checked already (status $look_status): $look_cache/report.txt" >&2
            else
                if [ ${#look_only[@]} -gt 0 ]; then
                    echo "look check: this branch touches only listed screens ($look_list): tools/client-test/look-regress.sh check ${look_only[*]}" >&2
                else
                    echo "look check: this branch touches client rendering or assets ($look_list): tools/client-test/look-regress.sh check (about 16 minutes)" >&2
                fi
                rm -f "$look_cache/key" "$look_cache/status"
                tools/client-test/look-regress.sh check "${look_only[@]}" > "$look_cache/check.log" 2>&1 || look_status=$?
                if [ "$look_status" -le 1 ] && [ -f build/look-regress/report.txt ]; then
                    rm -rf "$look_cache/current"
                    cp build/look-regress/report.txt "$look_cache/report.txt" && cp -r build/look-regress/current "$look_cache/current" \
                        && echo "$look_status" > "$look_cache/status" && echo "$look_key" > "$look_cache/key"
                fi
                echo "look check: $(sed -n 2p build/look-regress/report.txt 2>/dev/null) (log: $look_cache/check.log)" >&2
            fi
            if [ "$look_status" = 0 ]; then
                look_mode=pass
            elif [ "$look_status" = 1 ] && [ "${SHIP_LOOKS:-}" = accept ]; then
                local look_notes look_rest
                look_notes=$(git diff --name-only --diff-filter=AM origin/main...HEAD -- 'docs/progress/*.md' | grep -v '/README\.md$' || true)
                # shellcheck disable=SC2086
                if [ -z "$look_notes" ] || ! look_rest=$(python3 -B tools/look_guard.py accepted "$look_cache/report.txt" $look_notes); then
                    echo "SHIP_LOOKS=accept, but the progress note does not name every look that changed: add a line" >&2
                    echo "  - Looks changed: ${look_rest:-$(grep -E '^(changed|missing) ' "$look_cache/report.txt" | awk '{print $2}' | tr '\n' ' ')}(what changed and why)" >&2
                    echo "and ship again (the check is not run again for the same src/). Nothing was pushed." >&2
                    exit 1
                fi
                look_mode=accept
            elif [ "$look_status" = 1 ]; then
                echo "The look check found looks changed or gone (report: $look_cache/report.txt; each change marked in build/look-regress/):" >&2
                grep -E '^(changed|missing) ' "$look_cache/report.txt" | cut -c1-160 | head -12 >&2
                echo "Open each changed picture ($look_cache/current/) beside the old one ($look_dir/) first: a picture that comes out the same" >&2
                echo "twice is steady, not right (held-idle-stuck, 2026-12-21)." >&2
                echo "If a change is a bug, fix it and ship again. If it is meant, name each look on a '- Looks changed: LOOK, LOOK' line in the" >&2
                echo "note and ship again with SHIP_LOOKS=accept, which takes them into the baseline once it lands. Nothing was pushed." >&2
                exit 1
            else
                echo "The look check could not run (status $look_status, log: $look_cache/check.log):" >&2
                tail -5 "$look_cache/check.log" | cut -c1-200 >&2
                echo "Fix the client run and ship again, or ship with SHIP_LOOKS=skip when the client cannot run here. Nothing was pushed." >&2
                exit 1
            fi
        fi
    fi
    local landed status=0
    landed=$(tools/land.sh "$branch" "$title" "$body") || status=$?
    [ -z "$landed" ] || echo "$landed"
    [ "$status" -eq 0 ] || return "$status"
    # The baseline moves on to the code that landed, only now that it has.
    if [ -n "$look_mode" ]; then
        python3 -B tools/look_guard.py adopt "$look_dir" "$look_cache/current" "$look_cache/report.txt" "$(git log -1 --format=%h -- src)" \
            $([ "$look_mode" = accept ] && echo --accept) >&2 || echo "warning: the look baseline in $look_dir was not moved on: record it again on main" >&2
    fi
    # When main moved during the checks, tools/land.sh counts again and says the count: its line replaces this one.
    case "$landed" in *"Full CI:"*) ;; *) [ -z "$due" ] || echo "$due" ;; esac
    # The full CI runs on the GitHub mirror (the owner, 2026-12-09): its last finished run on main, so a red one shows at the next landing.
    if [ -f tools/ci_gh.py ]; then timeout 60 python3 tools/ci_gh.py --status 2>/dev/null || true; fi
}

ship "$@"; exit $?

#!/usr/bin/env bash
# Where things stand, as a fresh conversation's first command (the owner, 2026-11-16, b1116-tools): the time, main's head,
# the full-CI line and count from main's HANDOFF.md, this machine's last full CI (tools/ci-local.sh keeps it in its worktree's
# build/ci-last.txt; p1116-ci-result-file), each worktree's branch and state, the heavy jobs running and the heavy lock. Read only:
# it fetches origin and changes no checkout. The lock's lines are tools/heavy.sh --queue's: its holder and the jobs waiting. VR_STATUS_NO_FETCH=1 skips the fetch; VR_HEAVY_LOCK moves the lock it reads, as for
# tools/heavy.sh; VR_CI_WORKTREE moves the CI worktree, as for tools/ci-local.sh. A worktree where tools/fault.py has a fault in (its
# .fault-backup.json is there; VR_FAULT_FILE names another file, for the test) is always listed, marked FAULT IN PLACE, with a banner
# naming the files broken on purpose, so nobody reads them as the code (the owner's n1129d-fault-marker).
# Section summaries: N due (the section-summaries skill), when any are out of date (n1204p-da-section-summaries-run-4), printed last.
# The room: the characters left under each cap ContextSizeTest checks, LOW or OVER marked (n1203s-i-cap-headroom).
#   tools/stretch-status.sh
set -u
here=$(git -C "$(dirname "$0")/.." rev-parse --show-toplevel)
lock=${VR_HEAVY_LOCK:-/tmp/void-reclaimer-heavy.lock}
[ "${VR_STATUS_NO_FETCH:-}" = 1 ] || git -C "$here" fetch -q origin 2>/dev/null || echo "fetch: failed, showing the last fetched main"

# The sections whose written summary is out of date (tools/mission/summaries.py due --count; n1204p-da-section-summaries-run-4),
# started here in the background so its seconds (about 8 s cold) overlap the checks below, and printed last: one line, and only when
# some are due. Silent at 0, when the tool is missing, when it prints no number and when it is too slow (VR_SUMMARIES_TOOL names
# another program for the test, VR_SUMMARIES_WAIT the seconds to wait; review r3 of section-summaries-run).
summaries_tool=${VR_SUMMARIES_TOOL:-$here/tools/mission/summaries.py}
summaries_out=""
summaries_pid=""
if [ -f "$summaries_tool" ] && summaries_out=$(mktemp 2>/dev/null); then
    trap 'rm -f "$summaries_out"' EXIT
    (cd "$here" && timeout "$(( ${VR_SUMMARIES_WAIT:-30} + 5 ))" python3 "$summaries_tool" due --count --timeout "${VR_SUMMARIES_WAIT:-30}" 2>/dev/null | tail -n 1) > "$summaries_out" &
    summaries_pid=$!
fi

echo "now:    $(date '+%a %Y-%m-%d %H:%M %Z')"
echo "main:   $(git -C "$here" log --oneline -1 origin/main 2>/dev/null | cut -c1-110)"
handoff=$(git -C "$here" show origin/main:HANDOFF.md 2>/dev/null)
ci=$(grep -m1 '^\*\*Full CI\*\*' <<< "$handoff" | sed -E 's/\*\*//g; s/ When it runs.*//' | cut -c1-140)
# The count of game-code merges since that run, and whether a run is due or due soon, read from git (tools/ci_due.py --status).
# VR_CI_DUE_TOOL names another program for the test: the real count reads every merge since the last full CI.
due=$(cd "$here" && python3 "${VR_CI_DUE_TOOL:-tools/ci_due.py}" --status origin/main 2>/dev/null)
echo "CI:     ${ci:-no Full CI line in HANDOFF.md} | ${due:-not counted}"
# The full CI runs on the GitHub mirror (the owner, 2026-12-09): main's last finished run there, RED when it failed (tools/ci_gh.py).
gh_line=$(cd "$here" && timeout 30 python3 tools/ci_gh.py --status 2>/dev/null)
echo "${gh_line:-GitHub: not read}"

# This machine's last full CI. "running" with the run's lock free means it was cut off before its result.
ci_tree=${VR_CI_WORKTREE:-$(dirname "$here")/reclaimer-ci}
last=$(head -n 1 "$ci_tree/build/ci-last.txt" 2>/dev/null)
if [ -z "$last" ]; then
    echo "CI here: no run recorded ($ci_tree/build/ci-last.txt)"
elif [[ $last == running* ]] && flock -n "$ci_tree/build/ci.lock" true 2>/dev/null; then
    echo "CI here: stopped before its result (${last#running })"
else
    echo "CI here: $last"
fi

# The characters left under each cap ContextSizeTest checks, in this worktree, PROGRESS.md's two lists as a fold of the notes in
# docs/progress would leave them, LOW under 3% left (tools/progress_fold.py --room; the owner's n1203s-i-cap-headroom).
room=$(cd "$here" && python3 tools/progress_fold.py --room 2>&1)
sed 's/^/room:   /' <<< "${room:-cannot be counted: python3 tools/progress_fold.py --room printed nothing}"

# Only this worktree and those with work in them (changes, or a commit not on main); the rest are counted.
echo "worktrees (this one, and any with changes or commits not on main):"
quiet=0
fault_file=${VR_FAULT_FILE:-.fault-backup.json}
faulted=()
# Eight at a time, each into a file of its own, read back in git's order: with 349 worktrees one after another took half a minute
# (2026-12-22). A file is empty for a worktree that is only counted; a fault's path is on a second line. No optional locks, so a look
# here never stands in the way of a commit in that worktree.
tree_lines() { # FILE TREE
    local tree=$2 branch changed on fault="" state
    export GIT_OPTIONAL_LOCKS=0
    branch=$(git -C "$tree" symbolic-ref --short -q HEAD || echo "detached $(git -C "$tree" rev-parse --short HEAD)")
    changed=$(git -C "$tree" status --porcelain 2>/dev/null | wc -l)
    if git -C "$tree" merge-base --is-ancestor HEAD origin/main 2>/dev/null; then on="on main"; else on="NOT on main"; fi
    [ ! -f "$tree/$fault_file" ] || fault="  FAULT IN PLACE"
    if [ "$tree" != "$here" ] && [ "$changed" -eq 0 ] && [ "$on" = "on main" ] && [ -z "$fault" ]; then : > "$1"; return; fi
    state=$([ "$changed" -eq 0 ] && echo clean || echo "$changed changed")
    { printf '  %-24s %-32s %-12s %s%s\n' "$(basename "$tree")" "$branch" "$state" "$on" "$fault"; [ -z "$fault" ] || echo "$tree"; } > "$1"
}
scan=$(mktemp -d)
(
    n=0
    while read -r tree; do
        [ -d "$tree" ] || continue
        n=$((n + 1))
        [ "$n" -le 8 ] || wait -n
        tree_lines "$scan/$(printf %05d "$n")" "$tree" &
    done < <(git -C "$here" worktree list --porcelain | awk '/^worktree /{print $2}')
    wait
)
for file in "$scan"/*; do
    [ -f "$file" ] || continue
    { IFS= read -r line; IFS= read -r tree; } < "$file" || true
    if [ -z "$line" ]; then quiet=$((quiet + 1)); continue; fi
    printf '%s\n' "$line"
    [ -z "$tree" ] || faulted+=("$tree")
done
rm -rf "$scan"
echo "  ($quiet more, clean and on main)"
for tree in "${faulted[@]}"; do
    files=$(python3 -c 'import json, sys; print(", ".join(sorted({e["path"] for e in json.load(open(sys.argv[1]))})))' "$tree/$fault_file" 2>/dev/null)
    echo "FAULT IN PLACE in $(basename "$tree"): tools/fault.py has broken ${files:-its files} on purpose. Read them as the code only once it has put them back (tools/fault.py --restore there, if no run is going)."
done

# The bracket trick keeps pgrep from matching this script's own command line.
jobs=$(pgrep -af '[G]radleWrapperMain|[d]evlaunch|[B]ootstrapLauncher|tools/(verify|ci-local|gametest|land|ship|restart-test|showcase)[.]sh' || true)
if [ -z "$jobs" ]; then
    echo "heavy:  none running"
else
    echo "heavy:"
    while read -r pid rest; do
        printf '  pid %-8s %s (in %s)\n' "$pid" "$(sed -E 's/^\S*java\s.*?(GradleWrapperMain|devlaunch\S*|BootstrapLauncher)/\1/' <<< "$rest" | cut -c1-70)" "$(readlink "/proc/$pid/cwd" 2>/dev/null || echo ?)"
    done <<< "$jobs"
fi
# The lock and its queue as tools/heavy.sh --queue prints them (n1201d-status-shows-queue): the holder's process id, folder, command
# and time, each waiting job oldest first, and a count. That reads the kernel's table of locks and never takes the lock. Where it
# cannot tell (no /proc/locks), the old line: free or HELD, found by taking the lock for a moment.
queue=$(bash "$here/tools/heavy.sh" --queue 2>/dev/null)
if grep -q '^lock: ' <<< "$queue" && ! grep -q '^lock: *cannot tell' <<< "$queue"; then
    echo "$queue"
elif flock -n "$lock" true 2>/dev/null; then echo "lock:   free ($lock)"; else echo "lock:   HELD ($lock): tools/heavy.sh jobs wait"; fi

# The due count started after the fetch: wait for it now (it is bounded by its own timeout) and print its line last.
if [ -n "$summaries_pid" ]; then
    wait "$summaries_pid" 2>/dev/null
    due_count=$(tail -n 1 "$summaries_out" 2>/dev/null)
    if [[ $due_count =~ ^[0-9]+$ ]] && [ "$due_count" -gt 0 ]; then
        echo "Section summaries: $due_count due (the section-summaries skill)"
    fi
fi

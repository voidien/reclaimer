## Tooling: the debug-tools backlog merges by lines (2026-12-09, `backlog-merge-lines`)
- Closes: n1209m-idea-backlog-merge-union
- Lanes that each delete their own line of `docs/debug-tools-backlog.md` (and add one to a "Built on ..." list) conflicted when the lines sat next to each other, and `tools/ship.sh` stopped for a hand merge. New `tools/merge_lines.py BASE OURS THEIRS`, a git merge driver: a line-set three-way merge, so a line either side deleted stays deleted and a line either side added is kept after the line it follows on that side (both sides' adds at one spot, ours first; a line both added, once). It writes OURS and exits 0. Plain `merge=union` was not used: two neighbouring deletions share one hunk, and union keeps both sides of it, bringing both lines back.
- `.gitattributes` marks `docs/debug-tools-backlog.md merge=lines`; `tools/ship.sh` sets `git config merge.lines.driver "python3 tools/merge_lines.py %O %A %B"` right after its fetch, before it merges main (the config is shared by every worktree). Without the config git merges the file as it always did.
- `tools/verify.sh` runs `tools/test_merge_lines.py` when the script, its test or `.gitattributes` changes; `docs/debug-commands.md` lists the script.
- Tests: `tools/test_merge_lines.py` (7): neighbouring deletions with a "Built" line added on each side, both sides adding at one spot, a line both add kept once, deletions by one or both sides, a last line with no newline, a real `git merge` in a scratch repo running the driver through `.gitattributes`, and the backlog's attribute in this repo.
- Faults (`tools/fault.py --same-test "tool python3 tools/test_merge_lines.py"`): 3 of 3 caught: a line deleted only by theirs kept (3 tests failed), a line both sides add kept twice (1), theirs' adds at a shared spot dropped (3).
- Not seen in a client: tool only.

## Decisions pending (for the owner)
- (n1209m-da-merge-lines-backlog-only) The driver is registered for `docs/debug-tools-backlog.md` only, not `docs/debug-commands.md`: that file is tables and prose, where a row both sides change would come out in both forms with no conflict shown, so it keeps git's own merge.

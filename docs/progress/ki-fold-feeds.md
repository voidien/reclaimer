## The fold says a note's known issues `docs/known-issues.md` hasn't got (2026-11-19)

The approved idea `n1118c-ki-fold-feeds` (the owner, 2026-11-19, the ideas page): a note's known issues are copied to `docs/known-issues.md` by hand (rule 6), which is easy to forget.

- `tools/progress_fold.py`: `known_issues(text)` finds a note's known issues: each bullet under a `## Known issues` heading (`###` and `####` too; its one paragraph if it has no bullets), and each bold `**Known issue:**` / `**Known issues.**` label, as a bullet or a paragraph, whose bullets count one each, else its own text counts one. "None." and "- None ..." are not issues, nor is a plain mention ("- Known issue: ... (`docs/known-issues.md`)", "The known issue ... is gone"), which notes write when they point at a line already there.
- `unread(note, text)`: when the note lists more known issues than `docs/known-issues.md` (beside its folder) has lines containing its slug (the file name less `.md`), a warning naming the note, both counts and the first issue. Nothing when the list file isn't there.
- Both `--check NOTE...` (which `tools/ship.sh` runs on a branch's notes) and the fold print it on stderr and carry on: the check still returns 0 for such a note, and the fold still folds and deletes it.
- Read against `PROGRESS.md`'s 1,385 entries: 223 have known issues by this reading, 435 in all, and a sample of eight read right. None of the 36 notes waiting in `docs/progress/` lists one, so nothing is said today.
- Tests: `tools/test_progress_fold.py`, 7 new (34 in all): heading bullets and None, a heading's lone paragraph, bold labels with their text or their bullets, a plain mention not counted, a warning with one line short, none with all lines there or no list file, and `main()` saying it at `--check` and at the fold without refusing either.
- Seen to fail: 9 of 9 faults caught, by hand (`tools/fault.py` runs only GameTests and unit tests; each fault through the scratch helper that drops `__pycache__` before and after): "None" counted, a label's bullets ignored, a bullet label running into the next bullet, the count one short (`named + 1`), `--check` never warning, the fold never warning, `--check` refusing, a plain "Known issue:" counted, a missing list file warning. The plain-mention fault was first written with the closing `**` still required, changed nothing, and was run again as a real break.
- Not seen in a client: tools only.
- Docs: the head of `tools/progress_fold.py`, `docs/progress/README.md` (the known-issues paragraph), `docs/debug-commands.md` (the `progress_fold.py` paragraph); `docs/approved-ideas.md` drops the row.

## Decisions pending (for the owner)

- (n1119u-ki-warn-not-refuse) **The known-issues check warns, never refuses** (my default, 2026-11-19 solo stretch). Refusing would stop a ship, or the whole fold, on a wording miss: the count can't tell an issue moved to `docs/known-issues.md` in other words, or under another slug, from one forgotten. A warning on stderr at the ship's `--check` is seen while the branch is still open. Say if a ship should stop on it instead (one line in `check()`).

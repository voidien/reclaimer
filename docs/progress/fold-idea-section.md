## Tools, an idea can carry its section, and the fold keeps it when the idea moves to the approved list (2026-12-04, fold-idea-section)
- `tools/progress_fold.py`: an idea bullet under `## Ideas for the owner` may end with `(section: ID)` (a full stop after it is fine; a multi-line bullet is read on its last line). The ID is an id, alias or retired id of `tools/mission/sections.json`, read from `origin/main` with `git show` (the file on disk is the fallback; if neither reads, the tags are not checked).
- `--check` refuses an unknown tag only in a note the branch adds (`git diff --name-only --diff-filter=A origin/main...HEAD -- docs/progress/`, `branch_added()`). In any other note, and in the fold itself, it prints a "said only" line and carries on, so the session-end fold never stops on an old note.
- `--prune-ideas` already moves an idea word for word, so the tag goes with it to `docs/approved-ideas.md`; a test now holds that.
- `docs/progress/README.md` and the `progress_fold.py` row of `docs/debug-commands.md` say it in a sentence.
- Tests: `SectionTag` in `tools/test_progress_fold.py` (a known id, alias and retired id fold and keep the tag; an unknown tag in an added note fails `--check`; a tag on a longer idea's last line is read; the same tag in a note not added only warns and the fold runs; the fold warns of an added note too; a tag not at the end or on a non-idea line is not read; an unreadable map skips the check; `--prune-ideas` keeps the tag).
- Seen to fail (`tools/fault.py`, `tool python3 tools/test_progress_fold.py`): 5 faults, each caught at its own case: an old note refused too, an added note not refused, the tag read off the first line only, the fold's warning left out, retired ids left out of the known names.
- Not seen in a client: a tool change with no player text.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204q-da-fold-idea-section-1: the tag is optional, at the bullet's end, since every idea already written has none.
- Decided alone, yours to undo: n1204q-da-fold-idea-section-2: refuse only a note the branch adds (`--diff-filter=A`, not a changed one), so the session-end fold and old lines never stop; a changed old note only warns.

## Ideas for the owner
- (n1204q-i-fold-idea-section-tag-hint) **`--check` could name the nearest section for a misspelt tag** (a "did you mean cc?" line), as it is a one-word slip on a phone.

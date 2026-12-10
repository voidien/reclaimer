## Tools: the check refuses a new idea with no short id (idea-needs-id)

2026-12-10, tools, under the standing yes (backlog row n1201c-idea-needs-id).

- Closes: n1201c-idea-needs-id

## What was built
- `tools/progress_fold.py --check` (so `tools/ship.sh`): an idea under a note's "Ideas for the owner" with no short id, as `idea_id()` reads one ("- (n1210x-slug) ...", or the id first, bare or in backticks), is refused in a note the branch adds and only said of any other, as the unknown section tag already is (`ideas_without_id`, `id_warning`). The fold itself never refuses it, so the session-end fold never stops on an old note. About 340 ideas in `PROGRESS.md` have no id and can leave the list only by hand; this keeps new ones from joining them. Of the 90 notes waiting today one has an idea, with an id.
- Tests: three in `tools/test_progress_fold.py` (refused in an added note, said only in another, the three id forms pass).
- `docs/progress/README.md`, "Short ids on ideas", says so; the backlog line is gone.

## Decisions pending (for the owner)
- (Decided alone: tools; row `n1210n-da-idea-needs-id`.) Refused only in a note the branch adds, said of any other, as the section tag check does, so no old note stops a ship or the fold.

Not seen in a client: a tool change.

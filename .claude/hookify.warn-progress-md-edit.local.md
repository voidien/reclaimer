---
name: warn-progress-md-edit
enabled: true
event: file
conditions:
  - field: file_path
    operator: regex_match
    pattern: (^|/)PROGRESS\.md$
---

**`PROGRESS.md` is the folded record: a PR doesn't edit it** (`HANDOFF.md`, the standing rules' "Docs"; `docs/progress/README.md`). Editing it in a feature PR was the main source of merge conflicts.

- What a PR finished, and its known issues, go in a new `docs/progress/<slug>.md`.
- An idea or an unattended default goes under `## Ideas for the owner` or `## Decisions pending (for the owner)` in that same file. The fold moves those bullets into `PROGRESS.md`'s lists.
- Only `python3 tools/progress_fold.py` writes `PROGRESS.md`, in a docs-only PR at the end of a session.

If this is that fold PR, or the owner asked for this edit, go ahead.

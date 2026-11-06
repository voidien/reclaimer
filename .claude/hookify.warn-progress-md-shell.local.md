---
name: warn-progress-md-shell
enabled: true
event: bash
conditions:
  - field: command
    operator: regex_match
    pattern: (sed\s+(-\w+\s+)*-i\w*|perl\s+-\w*i)[^|;&]*PROGRESS\.md|(>>?|\btee\s+(-a\s+)?)\s*['"]?[^\s'"]*PROGRESS\.md|PROGRESS\.md['"]?\)?\.write_text|open\([^)]*PROGRESS\.md['"]\s*,\s*['"][wa]
  - field: command
    operator: not_contains
    pattern: progress_fold
---

**This command writes `PROGRESS.md`, the folded record: a PR doesn't edit it** (`HANDOFF.md`, the standing rules' "Docs"; `docs/progress/README.md`). Editing it in a feature PR was the main source of merge conflicts.

- What a PR finished, and its known issues, go in a new `docs/progress/<slug>.md`.
- An idea or an unattended default goes under `## Ideas for the owner` or `## Decisions pending (for the owner)` in that same file. The fold moves those bullets into `PROGRESS.md`'s lists.
- Only `python3 tools/progress_fold.py` writes `PROGRESS.md`, in a docs-only PR at the end of a session.

If this is that fold PR, or the owner asked for this edit, go ahead.

## away-work-ci: an away-work night runs the full CI if one is due, and its summary opens with the result (2026-11-28)

The owner's answer of 2026-11-28. Docs only (the `away-work` skill).

- Before a night ends, and before any early stop, `tools/ci_due.py --status` is asked with half an hour left; "due soon", "due now" or "overdue" means the night stops shipping and runs the full CI on the Omen, and records a green one. It replaces "a night in which game code merged ends with a full CI".
- The morning summary's first line is always the full CI: green or red with the commit and the seed, or "not run" with why, which says plainly when one was due and the night could not run it. The phone line starts with it too.

Known issues: none.

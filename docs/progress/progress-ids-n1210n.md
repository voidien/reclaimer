## Docs: 12-10 row ids take their batch letter (progress-ids-n1210n)

2026-12-10, docs. The decisions page's builder (`tools/decision-page/build.py`) refuses a row id with no batch letter after its month and day, so the 12-10 rows go on the Running page as `n1210n-*`. Eleven notes and two known-issue files cited them as `n1210-q-*` and `n1210-da-*`; an answered row's bullets leave "Decisions pending" only when the ids match, so they now read `n1210n-*` (`docs/known-issues.md` built again). The idea slug `n1210-cc-test-whole-files` is not a row and is left alone.

## What was built
- The ids renamed in 12 files; no other text changed.

## Decisions pending (for the owner)
- None.

Not seen in a client: a docs change.

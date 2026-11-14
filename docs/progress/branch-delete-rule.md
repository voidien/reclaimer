## Tool: sessions may delete a landed branch on the forge (2026-11-13)
The owner's answer on the Running page (`n1113u-branches`, "Allow it: add a permission rule, and a session deletes them", confirmed 2026-11-13): `.claude/settings.json` now allows `git push origin --delete <branch>`, which the auto-mode check refused before. Only `origin` (the forge); GitHub stays untouched while its guard rule holds. The landed branches bundled in `reclaimer-archive/branches-2026-11-13.bundle` and `parked-client-check.bundle` are deleted after this lands.

## Decisions pending (for the owner)
- None.

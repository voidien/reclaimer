## Docs: the workshop's new-addon skill is corrected, and known issue L199 closes (2026-12-01)
Answers n1201a-p-workshop-skill ("Fix both lines in the workshop skill and close L199").
- **In the owner's workshop repo** (`~/Projects/reclaimer-workshop`, a local commit only, 61e8283, not pushed): `.claude/skills/new-addon/SKILL.md` no longer says four api types leak internal ones (none do now; reclaimer's `ApiReachesTest` checks the api), and no longer says Create, Sable and Aeronautics are "never read": reading their code for interop is fine (names, `javap`, a published sources jar; the owner, 2026-11-28), never copying it, and never editing, building or debugging theirs.
- **L199** ("The workshop repo's `new-addon` skill (lines 40 to 42) still says four api types leak") is fixed by that commit: its file is deleted and the list rebuilt.
- **Tests:** docs only.

## Decisions pending (for the owner)
- None.

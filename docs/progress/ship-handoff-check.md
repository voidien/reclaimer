## Tooling: tools/ship.sh warns when a note is not a whole handoff (2026-12-08, ship-handoff-check)

- The handoff check of the owner's answer n1207a-workflow-tools ("extend the existing tools as listed"; `docs/approved-ideas.md`, line of n1207a-workflow-tools): `tools/ship.sh`, after the player-text warning, reads each `docs/progress/*.md` note the branch adds or changes (README aside) and warns, one line a note, when it lacks what changed (a `- ` bullet), what was tested (`Tests:`, `Seen to fail`, `fault.py`, a GameTest, a unit test), what is not known yet (`Known issues`, `Not seen`, `Client look:`, `Left:`, `Not reproduced`, unverified) or a ref (a row id, a commit hash, a slug in backticks). A warning, never a stop.
- Measured on the 14 notes on main at 9d995d300: 14 say what was tested, 13 what is not known (lookup-misses does not), 12 give a ref (armored-plating-steel and plate-tag-metals do not).
- Tests: `tools/test_ship.sh`, a note with no test line is warned about and still lands, a backticked slug counts as a ref, a whole note is not warned about.
- Seen to fail (by hand, 1 of 1 caught): the tested check inverted fails "a note with no test line is warned about".
- Docs: `docs/progress/README.md`, "A note is a handoff".
- Not seen in a client: a tool's warning line.
- Known issues: none. The blast radius and overlap warning of the same row still wait while Mission is paused, so the row is not closed here.

## Decisions pending (for the owner)

- None.

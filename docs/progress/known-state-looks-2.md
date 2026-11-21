## `/vrphoto screen` takes a look for each line it had none for: a full Backup Core, one the player cannot pay for, the Probe's six reasons, the Fabricator's empty Grid (2026-11-20, `known-state-looks-2`, the T14)
Client debug tool only. `docs/known-issues.md` named four states `/vrphoto screen` had no picture of. Each has one now (`screen NAME STATE`, tab-completed, listed in the `screen` row of `docs/debug-commands.md`):
- `backup_core full` (all three charges, the sunlight bar empty, Charge grey, the "All 3 charges are full." line), `backup_core poor` (short of the dust a charge takes: "Needs 6 more Metallic.") and `backup_core narrow` (no room for it: the Replicator's "Needs room for ..." sentence). The two that depend on what the player holds read a made-up purse (`BackupCoreScreen.Purse`, a picture-only override like `shownSkyLight`), not the real dust, so the picture is the same for every player and no attachment changes.
- `probe no_payload`, `no_casing`, `no_target`, `out_of_range`, `no_rotation`, `no_energy`: one look for each entry of `ProbeLauncherBlockEntity.WHY_NOT`, built from that list, so a seventh reason is a state without anyone adding one (`DebugScreensTest` fails if the two differ). Only the menu's status number changes.
- `fabricator_grid empty`: the Grid with nothing laid out.

`DebugScreensTest` checks the Backup Core's looks give the reason they are named for (the Replicator's dust and storage lines, the core's full line, whatever the player holds), that each Probe look changes only the status slot and that the list of states is the list of reasons.

Client look: all ten read in a client at 1280 x 720 (GUI scale 2). The six Probe reasons are short lines and fit beside the Fire button; the full, poor and empty Grid pictures read well. One defect: the `narrow` look's line, a sentence and a half, runs past the right edge of the panel (and of the screen). Not fixed here: it is the next PR (`wrap-core-reason`, noted in `docs/known-issues.md`).

Not seen in a client: the looks at other GUI sizes, and a reason line in a language other than English.

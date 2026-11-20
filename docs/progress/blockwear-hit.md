## `debug blockwear` says how hard a crash wears a block, and `debug blockwear hit` tries one (2026-11-19)

The approved idea `n1117k-blockwear-hit` (the owner, 2026-11-19, the ideas page). The crash wear numbers (`blockWear.softerPerStage`, `blockWear.crashStageStep`) could only be tuned by flying decks into each other.

- `debug blockwear` (at a position or the looked-at block) prints a second line (`BlockWearDebug.crashLine`): the block's hardness to a crash at its stage, its own hardness and how much softer a stage makes it, then how hard a crash must be to wear it one stage, two, and so on, the last breaking it (`BlockWear.crashLadder`, a pure function beside `crashStages`). With wear off in the config, one rung: the crash that breaks it. An unbreakable block, or one in `#void_reclaimer:crash_proof`, says so.
- Aboard a vessel the line also gives the speed, in blocks a second, at which that vessel, at its mass, must hit something for each rung (`CrashRules.speedFor`, past `crash.safeSpeed`): a vessel's crash wears its own blocks as hard as what it meets.
- `debug blockwear [<pos>] hit <hardness>` hits the block with a crash that hard, through `ShipCrash.hit` as a vessel's crash does: the `ShipCrashEvent` (with speed 0), then a block that wears wears by `crashStages`, and any other breaks. A crash softer than the block does nothing, as in a real crash, which never reaches it; it says what came of it (the new stage, broken, or kept by a listener).
- Tests:
  - unit test `BlockWearTest.theLadderSaysHowHardACrashWearsABlockEachStageUntilItBreaks`: each rung wears a block by exactly its count and just under it by one fewer; a damaged block has two rungs; an unbreakable one none;
  - GameTest `BlockWearGameTests.debugBlockwearSaysHowHardACrashWearsABlockAndTriesOne`, on a vessel of two gondola hulls: the line's hardness, its second and last rungs and the vessel's speeds; a crash softer than the hull does nothing; the command's `hit` just past the second rung wears it to damaged; one past the damaged hull's last rung breaks it.
- Seen to fail: 5 of 5 faults caught (`tools/fault.py`): the ladder's last rung one step too high, a damaged block's ladder as long as a whole one's, a crash softer than the block that wears it anyway, the vessel's speeds left off, the last rung not saying it breaks.
- Not seen in a client: chat lines only, their text and the crash's wear checked by the GameTest.
- Docs: `docs/debug-commands.md` (`debug blockwear`); `docs/approved-ideas.md` drops the row, and the row of `n1118a-ghosts-debug-verdicts`, built in `ghosts-verdicts`.

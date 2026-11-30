## Asteroid tug: a tug set down with its ship's blocks lets its rock go (L115) (2026-11-30)
- **What changed:** `AsteroidTugBlockEntity.holdAgain`, the tick of a tug that still names a rock but holds no joint, lets the rock go as lost (`RockTowEvent.LetGo.Reason.LOST`) and reads `not_on_ship` ("The tug must be built into a vessel.") when the tug's block is in the world, outside Sable's plots: its ship was set down as blocks (a station's Anchor, Aeronautics' disassembly), which copies the tug's data, rock and all. Before, it found no ship under it and returned, so it read as holding a rock for good and waited for a ship it was no longer on. A tug in a plot with no ship there yet (a load in progress) still waits, as before.
- **Tests:** GameTest `AsteroidTugGameTests.aRockHolderCarriedToAnotherLevelLetsItsRockGo` (made-up data in the overworld, as a set-down copies it): its tug in the rock's own level, which it said waits, now lets the rock go and reads `not_on_ship`, the rock no longer towed. New GameTest `aTugOnAShipWaitsForARockNotLoaded` keeps the old check where it belongs: a tug on a ship naming a rock that is nowhere loaded still holds after 60 ticks.
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- **API:** `RockTowEvent.LetGo.Reason.LOST`'s javadoc, and its row in `docs/design/extension-points.md`, add "or set down as blocks"; no new value.
- **Known issues narrowed:** L115 loses "a tug whose ship is set down keeps waiting" (and its `holdAgain` note).
- **Design doc:** `docs/design/plans.md`, the tug's PR 1 line: what a set-down tug does.
- **Found by:** the known-issue triage of the 11-29d stretch (its pick #1).
- Not seen in a client: no text or drawing changed (the status line is the existing `not_on_ship`).

## Decisions pending (for the owner)
- (n1130j-tug-set-down) A tug set down with its ship's blocks lets its rock go as "lost" and reads "The tug must be built into a vessel.": the default taken (a gameplay rule, so a question). The other choices: let it go as "released", or keep the rock's name so the tug takes it again when built into a vessel once more (it would read as holding meanwhile, the old behaviour).

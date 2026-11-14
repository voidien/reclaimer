## 2026-11-13: Asteroid tug: a rock whose ship is removed for good is lost, not held for ever (`TowedRocks`)
A known issue of tug PR 1 and PR 4: a towed rock, or one a Docking Clamp kept as a ship, whose ship was removed for good (a command, an addon) kept its tug or clamp "holding" a ship that would never load again, waiting to make its joint again.

- **`TowedRocks`** now also lists the rocks loaded clamps keep as ships (`keep`, `unkeep`: as a clamp keeps one, loads or is put back keeping one, lets go, loses it, is broken or unloads), and hears Sable say which ships are removed for good and which only unload (a `SubLevelObserver`, as `ShipResume` and `Relays` do, installed with the mod). A held or kept rock removed for good is marked `gone` until its holders have let it go.
- **The tug** that holds a gone rock lets it go as lost (`RockTowEvent.LetGo` with `isLost()` true) and reads `lost`; **the clamp** that keeps one forgets it and reads `lost`. Both on their next look (every 5 ticks).
- Kept rocks are still minable: the list of kept ones doesn't make a rock "towed".
- **Tests:** GameTest `AsteroidTugGameTests.aRockRemovedForGoodIsLostByItsTugAndItsClamp` (a towed rock and a kept rock removed with `removeSubLevel(REMOVED)`: the tug reads `lost` and tells a lost let-go, the clamp reads `lost` and keeps nothing, and neither rock stays on the gone list).
- **Fault checks (`tools/fault.py`, 4 of 4 caught):** the tug not asking ("HOLDING, still holding"); the clamp not asking ("KEPT, still holding"); the observer taking unloads for removals (the tug still holding); the clamp not listing what it keeps ("KEPT, still holding"). The tug and clamp tests (10) pass with it.
- Docs: `docs/CC_PERIPHERALS.md` (what `lost` means for the tug and the clamp).

**Known issues.**
- A rock removed for good while its tug or clamp is not loaded is not heard: that holder waits on it again when it loads, as before.

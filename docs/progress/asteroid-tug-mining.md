## 2026-11-13: Asteroid tug, PR 2: a towed rock can't be mined, and the tug tells of its grabs (`TowedRocks`, `RockTowEvent`)

**Finished.** The owner's answers on the tug (2026-11-02) said no mining while towed. That rule is built here, along with the grab event `CLAUDE.md` asks for ("Extensibility" 4).

- **No mining while towed** (`asteroid/TowedRocks`): the rocks loaded tugs hold now, by their ships' ids, with the tugs holding each (two tugs may hold one rock). A tug adds its rock as it grabs it and as it loads holding one. It takes the rock off as it lets go, loses it, is broken or unloads. The list is not saved: tugs fill it again as they load, so a rock whose tug is not loaded can be mined, and a rock is never stuck "towed" by a tug that is gone.
  - A `BreakEvent` at `HIGH` priority, before the drill's own rules (`Drilling`), keeps every block of a held rock. That stops a body's drill, laser or Matter Harvester, a deployer (Create 6.0.10 posts the event through `CommonHooks.fireBlockBreak`) and a turtle (CC: Tweaked 1.120.2 digs through `ServerPlayerGameMode.destroyBlock`, which posts it); both read in their bytecode. The player reads "A towed rock can't be mined. Let it go first." in the action bar; a fake player reads nothing.
  - Create's drills break with no player and fire no `BreakEvent`, so `CreateBlockBreakMixin` (`BlockHelper.destroyBlockAs`, at its head) keeps them off a held rock too.
  - Helper drones and drills placed in the world need nothing: they scan the world's blocks only, never a ship's plot. Ramming (`BodyCrash`) is not mining and is left alone.
- **`RockTowEvent`** (`api.event`), in `docs/design/extension-points.md`:
  - `Grab` is cancelable and fires before anything moves, after the tug found and counted the rock. It carries the rock's ship (null for rock of the world), the block the face touches and the block count. Cancelled, the rock stays as it is and the tug reads `refused` (new status, also to a computer).
  - `LetGo` fires after a let-go by hand, redstone, a computer or a broken tug (`isLost()` false), or a rock lost after a load (`isLost()` true).
  - Both carry the tug's block in its ship's plot and its ship (`RockTowEvent.NO_SHIP` when that ship is gone).
- **Tests:** GameTests `AsteroidTugGameTests.aTowedRockCantBeMinedTillLetGo` (a test player with a drill can't break a held block, nor a Create drill's `destroyBlockAs`; after the let-go the same break goes through) and `aTugTellsOfItsGrabsAndAListenerCanRefuseOne` (a tug on a ship named `vr_test_refuse_tow` reads `refused` and the rock stays world blocks; renamed, it grabs, lets go and grabs the loose rock again, 27 blocks, with four events in order). The test listener (`TestEventListeners`) acts only on ships named `vr_test_*`.
- **Warm runs:** `TowedRocks` clears its list on the server's stop, so it is in `WarmRuns.SESSION_STATE` (`WarmRunsTest` asks every such class to be).
- **Fault checks (`tools/fault.py`, 4 of 4 caught):** the `BreakEvent` not cancelled ("a body's drill mined a towed rock"); the mixin not cancelling ("a Create drill mined a towed rock"); a cancelled `Grab` ignored ("a refused grab: HOLDING"); the grab not listing the rock as towed ("the held rock's block ... doesn't read as towed").

**Known issues.**
- A player in creative is kept from breaking a held rock too: the `BreakEvent` cancel doesn't ask about game modes.
- No test digs a held rock with a turtle; the bytecode says it posts the event.
- Fire, explosions and other blocks breaking on their own are not mining and are left alone.

## Decisions pending (for the owner)
- **A player in creative can't mine a held rock either.** Default: the rule holds for every player, the same as for the drill. Row `n1113z-tug-creative` on the Running page.

## Ideas for the owner
- None.

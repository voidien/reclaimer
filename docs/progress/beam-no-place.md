## A Tractor Beam's hand never takes what it draws in (2026-11-26, `beam-no-place`)
The owner's answer in the briefing of 2026-11-26 (row n1126b-beam-sets-the-drop, "Fix it"). Replay finding 63: with every pack slot full but the selected hand slot, a drop the Tractor Beam drew in landed in the hand, and the right button still held set it down as a block where the crosshair pointed, so a mined Depot read as lost.

- `InventoryLock.keepsHandEmpty`: while the active tool works on its own (`ToolModuleType.worksOnItsOwn`, the Tractor Beam), the empty hand takes no item picked up or given, not even as the last slot free. `InventoryLockMixin` (`Inventory#add`) and `InventoryLock.keepsOut` (NeoForge's player item handler) both ask it. A drawn-in drop still goes to a pack slot first, as before; with none, it stays out.
- `PackFull.takes` does not count that hand as room, so "PACK FULL" shows while such a drop lies at the body.
- With nothing ever in the hand while the Beam is active, a held use has no block to set down: no client change.
- A tool that needs a key (the Nanite Swarm, the Harvester) is as before: its hand fills when nothing else is free, and nothing is refused.
- `TractorBeamGameTests.whatABeamDrawsInLeavesTheHandEmpty` extended: only the hand free, `Inventory#add` refuses, `keepsOut` refuses, PACK FULL shows, a drop touched stays out; a pack slot freed, the drop lands there and the hand stays empty; with a Swarm the hand still fills.
- The known-issue line for finding 63 is deleted. `docs/design/replicator-and-tools.md`, `ui.md` and `extension-points.md` (`worksOnItsOwn`, the player's item handler) say the rule.
- Closes: n1126b-beam-sets-the-drop
- Seen to fail (`tools/fault.py`, 3 of 3 caught): the mixin giving the hand back as the last slot ("a Beam's hand, the only slot free, took an item"); `PackFull` counting the hand ("PACK FULL should show"); the rule for every tool ("an item was refused with the hand free").
- Not yet seen in the client: no HUD, hold or screen code changed; the Depot repeat of finding 63 is run in the replay's next sitting and written in its note.

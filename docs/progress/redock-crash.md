## A ship let go and docked again at once no longer ends the server (2026-12-26)

Fixes the known issue `release-and-dock-in-one-tick`.

- **What went wrong:** Sable looks through every ship for pieces broken off, 200 blocks a tick, at the head of each level's tick, and starts anew with every new ship. As a ship's blocks are laid down, one that has no neighbour yet waits in that look as a possible piece until the look reaches it. A ship emptied before then (docked, set down) is marked removed at once but dropped from the level's list only after the next look, so Sable split a ship that was already empty: "Sub-level assembly attempted inside plot of already removed sub-level", and the server ended. A straight bar has no such block; an H with legs of seven blocks does.
- **It was reachable in play:** both by GameTest: two clamps on one hull as the power goes from one to the other, and a computer's `release()` and `dock()` in one tick. Two more ways, with the same cause: a station set down in the tick it was assembled, and a station of more than 200 blocks set down a tick or more after.
- **The fix:** `ship/ShipSaveGuard`, which already dropped emptied ships before a save, does so before each level's tick too (`beforeTick`), with Sable's own `processSubLevelRemovals`. That is a moment earlier in the same tick, so nothing is seen of it. It covers every way a ship is emptied: clamp, collar, cradle, computer, station, Physics Assembler, a last block broken.
- **Not a wait in `DockedShip.take`, as the known issue proposed:** the look takes as many ticks as the ship has blocks for (a tick for each 200, or whatever Sable's config `sub_level_splitting_heatmap_steps` says), so no fixed few ticks would do, and it would leave the other ways open. So nothing is refused: the ship docks again in the same tick, with no new status, nothing to remember and nothing to save.

Tests: `RedockGameTests` (aero, four, a batch each): two clamps and a moving redstone block, the clamp's computer functions, a station set down in the same tick, and one of 381 blocks a tick later. Each was run alone with the guard's line taken out, and ended the server with that error; the computer's one also on Modrinth's Sable 2.0.6 (the others on this machine's patched 2.0.7). With the guard all four pass on both. `tools/fault.py` counts a crashed server as proving nothing, so the red runs were done by hand.

Found on the way and not fixed: a station of 3 blocks stood 6.4 blocks off after it docked and let go a hull of 380 (`dock-big-hull-moves-station`).

Not tested: a real computer running the two calls (the test calls the same functions the computer does), a Docking Collar and a Hangar Cradle by themselves (they use the same `DockedShip`), a Physics Assembler.

Not seen in a client: nothing new to see; an emptied ship goes at the head of the same tick as before.

## Ideas for the owner
- (n1226x-i-fault-named-crash) **Let `tools/fault.py` take a named crash as a caught fault.** Today it says a crashed server proves nothing, which is right when the crash is an accident. For a fix whose fault is the crash itself, a fault could name the message it expects. The four tests of `RedockGameTests` had to be seen to fail with scripts written by hand. (2026-12-26)
- (n1226t-i-reachability-mechanical) **Let `tools/reachability.py` read mechanical crafting patterns.** In the trial of Create: Split the Atom it called the turbine stage reachable when it was not, because it does not read what a Mechanical Crafter's pattern takes. (2026-12-26)

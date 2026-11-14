## 2026-11-13: Asteroid tug, PR 4: a clamp set to keep rocks holds one as a ship (`DockingClampBlockEntity`, `RockJoints`)
**Finished.** The owner's tug answer: "Anchoring is your choice with a clamp: locked as blocks or left as a ship." PR 3 built "locked as blocks"; this is "left as a ship".

- **The mode** (`station/DockingClampBlockEntity.keepsRocks`, saved as `keep_rocks`, off at first so every clamp works as before): a use with an empty hand toggles it (`DockingClampBlock.useWithoutItem`; a hand holding something passes, so blocks still place against the clamp), and CC `setKeepRocks(keep)` / `getKeepRocks()`. The goggles say "Holds rocks as they lie (use with an empty hand to change)" while it is on; the action bar says "Rocks: held as they lie, not docked." or "Rocks: docked as blocks, like any vessel." (the player's words never say ship: `ShipWordsTest`).
- **Keeping a rock:** docking, by power, sneak-use or `dock()`, finds the ship at the face as before; a loose rock (named `void_reclaimer:towed_rock` or `void_reclaimer:rock_fragment`, `asteroid/RockJoints.isRock`) with the mode on is held by a Sable fixed joint as it lies, at any angle, with no level-and-square check and nothing moved into the station's plot. Status `kept`; `kept_rock` and `kept_blocks` are saved, the joint is not and is made again after a load if the rock still touches the face (else `lost`). Every tug holding it lets go and reads "anchored" (`TowedRocks.anchored`, which PR 3's `ShipDockedEvent` listener now calls too), and it can be mined. Power off (if power took it), sneak-use or `release()` let it go, still a ship.
- **Not docked:** `isDocked()` stays false (the portal, the Helm's "Docked" row and CC read it for a vessel's blocks) and no `ShipDockedEvent` fires (its contract says the blocks are in the station's plot). `isHolding()` is new: a clamp keeping a rock is not free, so the Helm's docking mode and `approachDock` (`DockingApproach.nearestClamp`, `HelmBlockEntity.approach`) pass it by.
- **`asteroid/RockJoints`:** the tug's joint code, moved out so the clamp shares it: `isRock`, `rockAt` (the loose rock at a world point), `join`, `holds`, `drop`. The tug is unchanged in what it does.
- **`debug clamp`** (`ClampsReadout`) reads a clamp keeping a rock, and a lost one.
- **CC:** `getKeepRocks`, `setKeepRocks`, `getKeptBlocks`; `getStatus` adds `kept` and `lost`. In `docs/CC_PERIPHERALS.md`.
- **Tests:** GameTest `AsteroidTugGameTests.aClampSetToKeepRocksHoldsOneAsAShip` (a tug brings a rock to a clamp set to keep rocks: kept, not docked, 27 blocks, the joint holds, the rock still a ship, the tug anchored and the rock not towed; the station pushed south at 20 b/s carries it; let go, it stays a ship and the station, pushed back, leaves it behind). `CCPeripheralGameTests` checks the three new functions. The clamp and docking GameTests pass on both servers (main 10, aero 21), the Helm's way in included.
- **Fault checks (`tools/fault.py`, 4 of 4 caught):** the mode ignored ("the clamp kept the rock: DOCKED ... docked as blocks"); the tugs not told ("the tug once the rock was kept: HOLDING, still holding"); the joint not dropped on release ("the rock let go still follows the station: 0.013 blocks off"); CC `setKeepRocks` doing nothing. Not covered by a test: the joint made again after a load (`keepAgain`, the tug's `holdAgain` pattern), and the Helm passing by a clamp that keeps a rock.
- **Found while testing:** a ship pushed in the same tick a Sable joint is made to it does not move at all (the station stayed put, 0.00 blocks); five ticks later the push carries both. The tug's test already waited; the clamp's does now. PR 3's test now builds its station with the shared `clampStation` helper.
- Docs: `docs/design/plans.md` (tug PR 4 built; left: bigger rocks), `docs/design/ships-and-stations.md`, `docs/CC_PERIPHERALS.md`.

**Known issues.**
- No event when a clamp keeps or lets go of a rock (`CLAUDE.md`, "Extensibility" 4), and a listening computer hears no `vr_docked` for one. Row `n1113z-clamp-keep-event` on the Running page.
- A station that goes through the Atmospheric Portal leaves a kept rock behind (the portal carries docked blocks only).
- A kept rock whose ship is gone for good (removed by a command) keeps the clamp holding until it is let go by hand, as with the tug.

## Decisions pending (for the owner)
- **How the mode is set:** a use with an empty hand toggles it (sneak-use still docks and lets go), and CC. Default taken; a wrench or a screen would do as well. Row `n1113z-clamp-keep-toggle` on the Running page.
- **Only rocks are kept a ship;** a vessel at a clamp set to keep rocks still docks as blocks. Default taken, so a ship's pilot and the portal keep working as they do. Row `n1113z-clamp-keep-rocks-only`.
- **No event for a kept rock yet,** rather than reusing `ShipDockedEvent`, whose contract says the blocks are in the station's plot. Row `n1113z-clamp-keep-event`.

## Ideas for the owner
- A Ponder scene for the clamp's two ways with a rock, once the tug has one.

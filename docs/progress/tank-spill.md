## A tank of several blocks keeps its fluid as its ship docks, leaves, is made or set down (2026-12-26)

Fixes most of the known issue `tank-spills-as-it-moves`: 40,000 mB in a TFMG steel tank of 2 by 2 by 2 was 16,000 after each docking and each leaving, and in Create's own tank when it landed over a chunk border.

- **What it does:** a tank whose blocks all move together moves whole. Sable saves each block entity in the old place and loads it in the new; what is saved now names the tank's new places (`ship/MovedTanks`, called by `mixin/ShipMoveTanksMixin` on Sable's one method that moves blocks), so the tank never sees that it moved and never comes apart. After a quarter turn another block is at the lowest corner, which is the one that holds the fluid: the two change places in what is saved, as Create does in its contraptions.
- **Nothing in between:** no fluid is taken out and held, so there is no state to save. A save in the very tick of the docking finds one tank with all its fluid, once. Nothing new is written to a save, and worlds from before load as they did.
- **Which moves:** docking, hangar pads, leaving, a holder broken, Station Cores and Anchors, Helms, Simulated's Physics Assembler: all go through that one method. **Not the portal**, which lays its blocks down by itself.
- **Which tanks:** everything built on Create's Fluid Tank: Create's and its creative one, TFMG's steel, aluminum and cast iron, Create Propulsion's platinum tank and vessel. TFMG's Blast Stove is one by its code but is left to TFMG, to come apart and join as before: it has tanks of its own that a stove moved whole would not fill from its other blocks.
- **A tank the station built on to while it was docked** is split by Create before the vessel leaves, each block with its share. Before, the vessel took the whole amount along and the station's blocks shared some of it too.
- **What changes besides:** a tank that lands beside one of the station's of the same kind no longer joins it as it docks; it does once a block is built or broken there. A boiler or a distillation tower aboard stays one through a docking.

Tests: `MovedTankGameTests` (aero, eight): the seven kinds docking and leaving, over a chunk border each way, with what a save in that tick would hold; a quarter-turned docking at a real clamp; ships made and set down at all four turns, a lying vessel among them; a tank the station built on to; a boiler and a distillation tower; a tank that still names the place it left; a Blast Stove, left alone. Seen to fail (`tools/fault.py`), 8 of 8 faults: blocks saved without their new places as they dock, or as they leave; the fluid not handed to the new lowest corner after a turn; a lying tank measured as a standing one; a tank the station built on to not parted first; no look for the boiler or the tower once landed; a tank that still names its old place moved anyway; a Blast Stove moved whole.

Known limits, both as before: until its first tick in a new place, a block other than the controller hands out an empty tank of its own, as after a world is loaded; and a second distillation controller on a tower, which TFMG breaks as its tank joins, is broken during the docking, not two ticks later.

Known issues: `tank-spills-as-it-moves` is narrowed to the portal and TFMG's Blast Stove, Vat and Firebox, all read in the code and not tried. `DockFill`'s wait of 5 ticks stays, though one would do now.

Not seen in a client: how a tank looks in the first moments after a docking. The server sends each block as it stands, whole from the start.

## Decisions pending (for the owner)
- (n1226t-da-tank-no-join) A docked tank that lands right beside one of the station's of the same kind stays a tank of its own, with its own fluid, until a block is built or broken there. Before, the two joined as the vessel docked. The other option: they join as it docks, and the vessel leaves with an even share.

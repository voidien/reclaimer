## A dock turned round unloads the docked vessel (2026-12-26)

PR 4 of "Filling a docked vessel" (the owner's yes of 2026-12-25, `n1226b-core-more`): vessel to station, fluids and power.

- **What it does:** use a wrench on a Docking Clamp, a Docking Collar (any of its blocks) or a Hangar Cradle (any of the pad) and it is turned round: a pipe or cable at it now takes out of the held vessel's own tanks and batteries, as fast as it pulls, and none goes in. A wrench again turns it back. The action bar says which way it goes now, the goggles say so whenever it is turned round, and what goes out and how fast.
- **Saved** with the block (`fill_out`). A save from before this has none and fills the vessel, as it did. A pad has one direction, as it has one stop: a cradle that was turned as it stood alone turns the pad it joins.
- **Fluids:** each fluid aboard is listed once with all of it, so a Smart Fluid Pipe can pick one. The nearest tank goes first. What it says it gives is what it gives and what the tanks lose; a tank of several blocks counts once.
- **Power:** only out of batteries: what gives its power out by itself. The Helm, a Bunk, a gyroscope and a thruster keep theirs. Turned round it never says that it takes power, so no wire trades the same power back and forth.
- **As for filling:** the computer's stop, the five ticks of settling after a docking, nothing from the tick the vessel leaves, never the station's own blocks, never those of a ship docked to the vessel in turn.
- **Computers:** `isUnloading()` and `setUnloading(on)` on the clamp's and cradle's peripherals; `getFilling()` has two more states, `unloading` and `empty`. The help index was at its cap of 48,000 characters, so seven of its lines for these two blocks are shorter; what they said stands in the reference.
- **The wrench before this:** Create's wrench did nothing on the three blocks, sneaking or not, so no action was in the way. Sneaking still does nothing: picking the blocks up is as it was.
- **An Intake or a Helper Drone** never uses one of the three as a tank, whichever way it is turned. A drone may still bring fluid to one that fills.
- **Known limits:** a Hull Battery only pushes, so one that touches a turned dock gets nothing: a Wired Plate, a conduit or a cable goes between. A Crafts & Additions connector picks Pull or Push once, as it is placed: one placed at a turned dock pulls, vessel held or not, but one that stood there before the turn keeps pushing until a wrench sets it to Pull. One of each at the dock serves both ways. Where the wires of the two hulls touch, power can go round through the dock, as when charging (row `n1226x-da-dock-power-touch`); none is made or lost.
- **A hologram** passes a turned dock over, as one that fills: it shows the tank or battery beside it.

Tests: `DockUnloadGameTests` (aero, thirteen), the way a collar is turned over a restart (`aShipAtACollarOutlivesARestart`), `DockFillGogglesTextTest`, and the two peripherals' in `CCPeripheralGameTests`.

Client look: a Docking Clamp turned by a wrench, its message, and its goggles; the docked vessel's battery drained into the station's at 2,500 FE a second, and turned back it charged again. Not seen: the cradle and the collar turned round, and fluids drawn out by a pump. The Handbook and a Ponder scene do not tell of it yet.

## Ideas for the owner
- (n1226x-idea-dock-debug) `/void_reclaimer debug clamp` shows each dock's direction, its stop, whether it has settled, and what each face tells a cable. Why: a cable that brings nothing across cannot be told apart today from one that faces the wrong way or a dock that was stopped. (section: ships)

## Decisions pending (for the owner)
- (n1226x-da-dock-back-wrench) A plain use of a wrench turns the dock round; sneaking does nothing, as before. The other option: the wrench also picks the block up while sneaking, as with Create's machines.
- (n1226x-da-dock-back-power) Turned round, only batteries give power: our Hull Battery and Create Crafts & Additions' accumulator, and what a datapack adds that gives power out. The other option: the Helm and thrusters are drained too, and the vessel is left with none.
- (n1226x-da-dock-back-engines) Fluids come out of the engines' own tanks too, not only the fuel tanks, so an unloaded vessel may have no fuel left to leave by its engines. The other option: engines keep what they have.
- (n1226x-da-dock-back-stays) The direction belongs to the dock and stays for the next vessel. The other option: it turns back to filling as a vessel leaves.
- (n1226x-da-dock-back-one) One direction for fluids and power together, and one for a whole pad. The other option: a direction for each.
- (n1226x-da-dock-back-drone) A Helper Drone cannot take fluid from a turned dock, only a pipe can. The other option: a drone may carry it out.
- (n1226x-da-dock-back-names) The computer functions are `isUnloading()` and `setUnloading(on)`, and the new states of `getFilling()` are `unloading` and `empty`. Names stay once programs use them.

Old wording: none.

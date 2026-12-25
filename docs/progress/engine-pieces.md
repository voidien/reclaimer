## 2026-12-25: an Engine Bell, an Intake, a Strapped Fuel Tank and Heat Tiles (`engine-pieces`)
The owner's picks for a vessel's engines (`n1225d-engines`, `-engine-size`: "Go up to 6x6", `-engine-glow`: when the ship thrusts that way, `-prices`: as the pieces so far). Art made in code.
- **Kept by the owner on the agent board, 2026-12-25:** `n1225h-engines-keep`. Landed with the two other families kept that morning (`keep-stack`).
- **Engine Bell** (`hull/EngineBellBlock`): one block, or a square of up to 6 by 6 that becomes one round bell, with ribs outside and a dark inside. An unfinished square shows the smaller bells that fit. It glows inside while the vessel's own thrusters push the way the bell would, stronger with more thrust, and gives no thrust.
- **Strapped Fuel Tank** (`hull/StrappedTankBlock`): round, lying or standing; pieces in a line are one tank with domed ends and brass straps, 8 buckets a piece. Any piece takes a pipe or a bucket; what is in it is kept when the row is cut, saved, and carried aboard a vessel. Peripheral `strapped_fuel_tank` (`getTank`, `getFilled`, `getPieces`).
- **Intake** (`hull/IntakeBlock`): a scoop with a grille in its mouth, on any face, turned by a wrench. Looks only.
- **Heat Tile Plate:** a paint (blue dye) of black tiles, in every shape a Hull Plate has.
- From the Replicator at First Structure and by crafting, 4 at a time.
- Tests: `EnginePiecesGameTests`, `RemovalPathsGameTests.aStrappedTankKeepsItsFluidAboardAStationAndBack` (aero), `CCPeripheralGameTests.theStrappedTankIsAPeripheral`, `BellSquaresTest`, `BellShapeTest`, `BellThrustTest`, `BellMeshTest`, `TankSharesTest`, `IntakeLaidTest`. Faults (`tools/fault.py`): 12 of 12 caught.
- **Fixed after the review (2026-12-25):** an empty tank piece between two fluids takes what a piece broken beside it held, whichever of the two it was (it took only the one at its low end); and a patch of Engine Bells set in one go is cut into bells once a tick, not once for each block (`hull/TickMarks`; the review timed 4,096 at 5.6 s; not timed again). Tests: `EnginePiecesGameTests.aRowOfTanksIsOneTank`, `TickMarksTest`; 2 more faults, each caught.
Client look: 2026-12-25, a vessel's back with bells of 1, 2, 3 and 6 and an unfinished square, cold and lit by three Ion Thrusters; a bell cut short by glass behind it; tanks of 1, 3 and 5 lying and standing; intakes on a deck and a wall, each way; heat tiles as slopes, a slab and stairs; the four icons. The first look showed dark lines between the rings of the glow and a hard edge in its haze; both are gone in the second.

## Decisions pending (for the owner)
- (n1225h-engines-tiles) **What should the heat tiles be?** A paint of the Hull Plate with blue dye, so it has slopes, slabs and wear at once (taken) / a thin covering for one face of any block / both.
- (n1225h-engines-tank-size) **How much does a piece of the Strapped Fuel Tank hold?** 8 buckets, as Create's Fluid Tank (taken; `shipBlocks.strappedTankCapacity`) / 16 / 4.
- (n1225h-engines-tank-break) **A tank piece is broken and the rest of the row is full: what of its share?** It is lost, as a Create tank's is (taken) / it stays in the dropped piece / the piece can't be broken until it is emptied.
- (n1225h-engines-bell-size) **How far does a big bell stand out?** About three quarters of its width, so a 6 by 6 stands out nearly five blocks, and shorter where something is behind it (taken) / half its width / never past its own block. Only the bell's own row stops a body.
- (n1225h-engines-glow) **When does a bell glow?** From 5% of the thrust that way, less what pushes back, in one orange (taken) / at any thrust / the colour of the strongest thruster.
- (n1225h-engines-intake) **Which way does an Intake look when it is put down?** To the player, and a wrench turns it a quarter (taken) / away from the player, as air would come in at the bow.
- (n1225h-engines-price) **What do they cost?** 4 at a time at First Structure, by the Replicator or by hand (taken, as the pieces so far) / dearer for the tank, since it holds fluid.
- (n1225h-engines-weight) **How heavy are the bell, the tank and the intake?** 0.3 each (taken) / the tank heavier.
- (n1225h-engines-two-fluids) **Two tanks with different fluids meet in one row:** they stay two tanks and look like one (taken) / a domed end shows between them.

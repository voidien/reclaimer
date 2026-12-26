## A cable at a clamp, collar or cradle charges the docked vessel (2026-12-26)

PR 3 of "Filling a docked vessel" (the owner's yes of 2026-12-25, `n1226b-core-more`): power, station to vessel. The way back is PR 4 and is not built.

- **What it does:** a Docking Clamp, a Docking Collar (at the piece with the brass box) and a Hangar Cradle (any of the pad) take Forge Energy at any face, from a cable, a Wired Plate or a battery that touches them. It goes at once into the held vessel's own blocks, wherever they stand aboard, as fast as the cable brings it and each block takes it. It holds none itself, gives none out, and takes none with nothing held, no room, a computer's stop, or from the tick the vessel leaves. Never into the station's blocks, nor those of a ship docked to the vessel in turn.
- **The order:** batteries first (whatever gives its power out again), then the rest, such as the Helm; of each, the nearest to the holding block first.
- **One path with the fluids:** `station/DockCharge`, a part of PR 2's `DockFill`: the same look at the vessel's blocks once a second, the same five ticks of settling after a docking, the same stop. A new block tag, `#void_reclaimer:dock_charges`, says what is charged.
- **The computer's stop now covers both.** `setFillOn(false)` on the clamp's and cradle's peripherals stops power as well as fluid, and `isFillOn()` tells of both. PR 2 gave them the meaning of fluids alone.
- **Goggles** on the three: charging and how fast, how much the vessel's blocks hold of how much, full, or nothing aboard to charge. **Computers:** `getFilling()` has a new entry, `power`, with `state`, `rate`, `amount` and `capacity`. The help index did not grow.
- **No power is made:** a battery of several blocks counts once, and so do a Bunk's two halves and a joined Create Propulsion ion thruster (the review found both counted once a block, so the dock said it took more than it did and the cable lost the rest); two cables in one tick share what room there is; the vessel's own battery touching the dock is refused, so its power does not go round through the station.
- **A hologram** beside one of the three passes it over as a store, rather than show "0 of 0".
- **Known limits:** where wired blocks of the two hulls touch, power evens out between them as it did before, either way; what comes to the station's wires at the dock is pushed back aboard. None is made or lost, but it goes round and the goggles count it (row `n1226x-da-dock-power-touch`). A Wired Conduit that stood beside one of the three before this change shows its joint only after a block beside it changes.

Tests: `DockChargeGameTests` (aero, nine), `DockRateTest`, `DockFillGogglesTextTest`; `DockFillGameTests` reads the new entry, and `DockCrossingGameTests.nothingCrossesToADockedVesselThatTheStationsPipeAndPlateDoNotTouch` now stops the clamp, since its Wired Plate touches it.

Known issue added: `dock-power-big-pad-cost`.

Not seen in a client: the goggles' power lines, and a cable's joint at the three blocks.

## Decisions pending (for the owner)
- (n1226x-da-dock-power-tag) A cable charges only the kinds of block in the tag `#void_reclaimer:dock_charges`: our Hull Battery, Helm, Bunk, Ion and RCS Thruster, Reaction Wheel Gyroscope, Jump Drive, Relay, Mag Clamp, Vessel Sensor, Gravity Generator and Artificial Mass, Create Crafts & Additions' accumulator and Create Propulsion's ion thruster. Machines, lamps and Wired Plates are left out, and TFMG's accumulator, which by its code empties itself when its pieces join. The other option: everything aboard that takes power.
- (n1226x-da-dock-power-order) Batteries first, the nearest first, then the Helm and the rest. The other option: the Helm and thrusters first, so a flat vessel can fly sooner.
- (n1226x-da-dock-power-stop) One stop for a computer, for fluids and power together. The other option: a stop of its own for power.
- (n1226x-da-dock-power-touch) Where the wired blocks of a docked vessel and its station touch, power still evens out between them, so a station low on power draws some from the vessel. Left as it was. The other option: wires never share across the two hulls, and only the dock moves power.

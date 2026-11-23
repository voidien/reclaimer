## Twenty-four known issues in "Ships and stations", "Remote control" and "Replicator" read against today's code (2026-11-23, `known-issues-recheck3`)
Third step of the known-issues sweep of `docs/known-issues.md` (after `known-issues-recheck` and `known-issues-recheck2`). Nothing in the game changed.

The lines of those three sections with no date of 2026-11-23 and a claim the code can show were split between two read-only agents, twelve each, asked what the code does today and not whether the line is right, with file and line for each claim. I spot-checked the citations that changed a line (the pair name of the Anchor's restart test, the crash look from block centres, `AnchorHold`'s velocity call, `inOwnFolder`, `DroneRows.stale` and `moved`, `RailgunEnd.spill`). One verdict was wrong and is not applied: the line on the Anchor's missed-line test was called changed for a test name, but `anAnchorsMissedLineOutlivesACrash` is the `<name>` of a `BeforeRestart`/`AfterRestart` pair, as the harness names them.

- **Still so, 20 lines (dated, text kept):** a ship's corner clip (no test now: `aSpinningShipsEdgeStillBreaks` puts the arm's tip 0.4 inside the glass), the wedged fragment slab, Create Propulsion at the Helm, the dead-man mixin never seen to fail, the precision keeper's limits, the Anchor's stop after the step, its chunk unload with no let-go event, its first-tick line (the code reads the same for the events, now said on the line), the shared upkeep, the Core chest's closed slots, the older build's slots, the sunlight ray, the blueprint files (two lines), the Mag Clamp's gaps, the jump drive's search cost, the lost shell that stays at 1 health, the Uplink Seat, the body left on a parked ship, and the Replicator job's move.
- **Changed, 3 lines:** the blueprint line named "the same owner and name": the client's own `schematics/` wins by file name alone, whatever the owner (`BlueprintHolograms.inOwnFolder`). The drone takeover line's third claim: a seat's reach reads a row's place that catches up once a second now (`DroneRows.moved`, drone-picker 2c part 1). The kept-items line: the Cargo Railgun's crate carries them on whole now (`aBrokenRailgunSendsWhatItKeptInItsCrate`), and the Blueprint Printer's goggles say so beside the Fabricator's.
- **Cannot tell from code, 1 line (noted):** whether Sable has loaded the vessels stored at a jump's far end before the clear-spot search reads their boxes.
- **Gone: none.** No line was deleted.

Seen to fail: nothing to fail, docs only.

Client look: not applicable, nothing built.

## Ideas for the owner
From the agents' reads; none built:
- (t1123b-blueprint-name-shadow) **A look at the blueprint hologram's own-folder rule.** `BlueprintHolograms.inOwnFolder` checks the file name only, so a player's own `schematics/ship.nbt` would stand in for another owner's blueprint of the same file name and show the wrong hologram. Whether Create's own reading is by owner too is not read; it needs a look in a client with two files of one name, and a fix changes what a player sees.
- (t1123b-jump-clear-timing) **A debug readout of how long `JumpClear.find` takes.** It is the "not measured" of the jump drive's search cost, and `Jumps.check` runs the same search for a computer or pilot that polls it.
- (t1123b-dead-man-ion-test) **Two small GameTests for the dead-man mixin.** An ion thruster (a `ThrusterBlockEntity`) in a copy of `aTakenThrusterStopsWhenItsHelmStopsTicking` would run `PropulsionMultiblockDeadManMixin` without building a multiblock, and a stamped thruster not in `PERIPHERAL` that is not lapsed would close the other half of the known issue. Tests only.
- (t1123b-mag-clamp-anchor-test) **A Mag Clamp GameTest with an Anchor-held station and a rock between the ships,** covering the stall rule and the Anchor's pull together, the two gaps its known issue names.
- (t1123b-helm-list-ship-id) **Save the ship's id with the Helm's Propulsion list,** so a copied Helm drops the list instead of giving back strangers' thrusters. A saved format, so the owner's yes.
- (t1123b-lost-shell-log-once) **Log "lost a shell and could not wake" once per link,** not at every hit: a black hole's edge repeats it each tick the body stays at 1 health.

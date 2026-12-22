## 2026-12-22: The Shuttle leaves the game (body overhaul, step 6: `shuttle-out`)
- **Gone:** the Shuttle's 8 sections and their socket types, its Core Kit, Remote Shell, shell recipes at every price, chassis, size class, preset, rig, model, animation, textures and words. A Shuttle part in an old save is an item the game no longer knows; no old save is carried over (the owner, 2026-12-22).
- **Stays:** the first-person cockpit, parking aboard and a body that is only its hit boxes: the Frigate still uses them, and the test pack's `skiff`, a copy of the Shuttle with its numbers, holds them for an addon's body. A "shuttle" in the hatches' words, the Grid's and the ship benches' is a vessel of blocks, and those lines are unchanged.
- **Numbers that moved by themselves:** `#void_reclaimer:artifact_bases` loses 7 more items (from 92 to 85), so every other item is found that much more often in a big wreck. The one big body that went down through a portal is gone: only the Drone and the Mech do, and an addon's body whose size class lets it.
- Tests moved: `StandInBodyGameTests` and `StandInBodiesTest` compare only the freighter with the body it copies; the skiff's shape is fixed by its files (`tools/stand_in_bodies.py --check`). The lists of presets, shells, rigs and sockets lose their Shuttle rows. `BodyLookFacingTest` asks about the Drone, `FlightPhysicsTest` names an agile body.
- Tests deleted, each about the Shuttle itself: `shuttlePresetIsComplete`, `shuttleIsSmallerThanTheShipAtTheSameRank`, `theShuttlesSectionsAndKitTakeTheirComponentsAndPayTheRestInDust` and its price table `theShuttlesSectionsAndKitTakeTheirComponentsAndPayTheRest` (the rule that a kit short of one component is refused, and costs what its sections do, is still tested on the Frigate's kit).
- `OldBodyWordsTest` now fails on any text that names the Shuttle or the Titan.
- Run: `compileJava`, `compileTestJava` and `fastTest` on this branch; `runData` on it changed nothing. Both GameTest suites whole, once, on the top of the stack (`gone-body-starter`, with every branch below in it): main 2,768 passed, aero 371 passed. Not run yet: the restart tests, on any branch of the stack (`gone-body-starter`'s note lists them).
- Seen to fail: no test of this branch is new; the rules its moved tests hold are faulted in `titan-out` and `ship-out`.
- Not seen in a client: the creative tab, JEI and the Replicator without the Shuttle's items.
- Left: nothing of the Shuttle's but its copy in the test pack.
- Known issues: L225 deleted ("The mouse's feel in a Shuttle, and the third-person view"): it was a look by eye at a body that is gone. L76 reworded, since it named the Shuttle as the parked frame.

## Decisions pending (for the owner)
- (n1222z-q-wreck-finds) Big wrecks give the other parts more often, now that the old bodies' pieces are out of the pool: 7 here, and 7 for the Titan's before it. The other way is a rarer find in the wreck's loot, so the rate per part stays as it was.

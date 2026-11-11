## Held bodies 6.1b, part one: a parked big body moves by its own boxes (2026-11-11)
`Holds.holdParked` holds a big body flat on a face of a ship's frame, pointing the way it pointed (`Hold.yaw`, `BigBoxes.yaw`), and `Holds` then moves it by its several hit boxes (`bigSweep`, `stands`, `pushFromWorld`): no step, walk, jump or climb. The yaw is in `HeldStatePayload` (flag bit 8 and a float, only for a big body) and the saved hold (`yaw`, optional; an old save has none). Bodies of one box take the calls they took before. Nothing in the game makes such a hold yet: the rule (X for every body, a Shuttle that fits) is the next PR.

Tests: `HeldPlayerGameTests.aParkedShuttleRestsAndStopsOnItsOwnBoxes` (X 337_400); `BigBoxesTest.theYawOfAWayIsTheYawThatTurnsTheBodyToIt`, `SavedHoldTest.aBigBodysYawComesBackAndAnOldSaveHasNone`, `HeldStatePayloadTest`.

## Known issues: a parked big body (2026-11-11)
- A parked big body's eyes, its place in a wall check, its lift clear at release and its boots pull still go by its one small entity box (`Holds.eyes`, `inWall`, `liftClear`, `bootsPull`), as a flying big body's entity box is that small box too.
- Its drawn heading and its flying boxes (`BoxCollision.boxes`) do not follow the frame yet: on a turning ship the model and the boxes other bodies meet stay at its world heading while its held boxes turn with the deck. The third PR of 6.1b.
- A held body deeper than a tick's push in a world block is pushed twice on the server for a move claim (once in `acceptMove`, once in the sweep) and once on its client, so its moves are sent back until the overlap is worked off. Not new (the one-box `worldSweep` does the same), but a big hull on a moving ship meets asteroids more often. Found by the review of this PR; its own PR.
- A parked body's boxes are built several times a tick on the server (`Bodies.view` and `BigBoxes.stand` in the push, the sweep and the ground probe). Fine for one Shuttle; build them once per move before the Titan.

## Decisions pending (for the owner)
- **A parked big body that loses its boxes** (its sections taken off, or another body put on while it is held): my default is that it stops being parked and is held as any body of one box is, walking and all (`Holds.bigBody`). The other way would be to keep it parked and still.

## Ideas for the owner
- From the review of 6.1b part one: `debug hold <targets> park` (a variant of `debug hold` that calls `Holds.holdParked`), to try a parked Shuttle in the game by hand.
- From the same review: `debug held` (`HoldReadout`) should show a hold's yaw and "parked", and the box overlay should draw the boxes a parked body is really swept by (`BigBoxes.stand`), not its flying boxes.

## Big bodies aboard, 6.1a2: the frame's sweep moves several boxes (2026-11-10)
Second PR of Phase 6. It changes nothing in the game: a held body still moves by its one box.

- **Finished:** `space/hold/TurnedSweep` has `sweep(up, body, ...)` and `stands(up, body, ...)` for a body given as a list of boxes (what `BigBoxes.stand` gives), with and without a step, and `shifted`. The list moves, steps and lands as one. The old width-and-height calls run through the same code and build their box from the feet as before, so their numbers are the same to the last bit.
- **Tests:** `TurnedSweepTest`, four new: a body of one box moves as the box does (records equal, at three leans and three step heights); a long body stops where its nose meets a wall; it climbs a slab as one; it stands where any box of it rests. Faults caught: a step taken from where the body began; only the first box moved; only the first box asked whether it rests.
- **Next (6.1b), files planned:** `Holds.eligible`, `decide` (take a parked big body that `BigBoxes.fits`), `sweep`, `stands`, `pushFromWorld`, `worldBox`, `liftClear` (move by `BigBoxes.stand` where the body has boxes), `acceptMove`; GameTests; the reviewer once, as it changes the hold rule and the move claim.

## Decisions pending (for the owner)
- **How does a Frigate or a Shuttle park?** They have no thruster switch today (X is for bodies with legs), so the hold rule has no sign that one has landed and wants to be held. My default for 6.1b: X switches any body's thrusters off; a big body switched off in a field that it fits whole is held, falls to the deck and rides; X again lets go and flies. The page's `big-move` third option (needs Mag Boots or a Docking Clamp to stay) would replace this.

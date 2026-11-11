## G4, part two: gravity fields pull a vessel by its Artificial Mass blocks (2026-11-11)
- `station/MassPull`, a new step of the ship layer (after the test black hole's pull, before the speed limit): every running mass block aboard a vessel is pushed where it stands by all the fields that reach it (`GravityFields.at`: every generator's, its own vessel's included, big asteroids' natural gravity, Dense Cores'), added up to no more than normal gravity, by its mass as set. A push off the centre of mass turns the vessel. A vessel without a running mass block is never touched; a mass block in the world does nothing.
- `MassRules.impulse` is the pure maths; config `massKilograms` (10) is what a full block weighs to a field. Measured: a 5 x 5 iron deck with a generator and two mass blocks is 103 kg (about 3.7 a block) and gains 6.21 blocks a second each second in its own field, exactly as worked out.
- The peripheral gains `getGravity()`: the gravity at the block, as shares of normal gravity along the world's axes.
- The mass blocks loaded in each level are kept by `MassPull` (the block entity's `onLoad`, `setRemoved`, `onChunkUnloaded`), grouped by vessel once a tick.
- Tests: `MassPullGameTests.fieldsPullAVesselByItsMassBlocksAndNoOther` (X 341_000 and 341_100; the push, no turn, a vessel without stays put, no push once the mass is set to nothing, the computer's reading), `aFastVesselDoesNotOutrunItsOwnField` (X 341_200; at 29 blocks a second it is pushed every tick), `MassRulesTest.aFieldPushesByTheWeightOfTheMassSet`. Faults caught: the layer's step removed, the mass setting ignored, the impulse's scale.
- **Client check of Held bodies 6.1b (on `fcef5561`, not noted before):** on `scene frames`' 45 degree deck a Shuttle parked (`debug held`: "held by Frames deck, face up, by the hold rule", feet 1.463 above, standing), was drawn tilted with the deck inside its hit-box overlay, and `debug thrusters on` let it go. The four-view photo was too hard to read to confirm the nose's direction from pixels; the GameTest's numbers stand for that.

## Known issues
- **A drive has no top speed of its own.** A vessel's own generator pushes its own mass blocks for as long as both have power, so only the ships' speed limit stops it. Space Engineers is the same.
- **One odd reading, not explained:** with `massKilograms` at 1,000 (a hundred times the default) the test deck hit the speed limit in a tick, and a second later `MassPull.pushed` read zero though both blocks were lit. At the default, and at 29 blocks a second, the push is there every tick (`aFastVesselDoesNotOutrunItsOwnField`). Worth a look if anyone raises the number that far.
- No readout in the game shows what pushes a vessel yet (the goggles show the mass only); a computer's `getGravity` does.
- The block is not an extension point: an addon's own block can't be pulled this way (see the ideas).

## Decisions pending (for the owner)
- **How heavy a mass block is to a field:** `massKilograms` 10, so one full block in normal gravity gives a 100-block vessel (about 370 kg) 0.86 blocks a second each second, and ten give 8.6. Is that the feel wanted, or should a drive need many more blocks?
- **A mass block adds nothing to its vessel's own mass** (it is as heavy to push around as any block). Space Engineers' weighs 50 tonnes for real.
- **The gravity drive works with the vessel's own generator** (the owner's answer said its own fields count), with nothing pushing back: free thrust for FE. Said here so it is a choice, not a surprise.

## Ideas for the owner
- **Space Engineers' Space Ball** (the plan asks to raise it): a small rolling ball whose virtual mass a script sets, used as a cheap adjustable mass and a toy. Our block's 0 to 1 setting covers the adjustable part; a ball that fields carry about loose (an entity, not a block) would be the new part.
- **A pulled-mass interface in `api.gravity`**, like `GravitySource`, so an addon's block can be pulled by fields too. Small: `MassPull` would take the interface instead of our block entity.
- **`debug mass`:** a readout of each vessel's mass blocks, the gravity at each and the push (`MassPull.pushed` is there for it), and a line in the ship overlay.
- **A bigger deck field in `scene frames`** (radius 24), so a Shuttle fits and parks there without a `/data merge` first.
- **A goggles line on the mass block** with the gravity it stands in, so a builder sees a drive work without a computer.

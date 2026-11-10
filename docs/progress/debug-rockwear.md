## Debug: `debug rockwear` (2026-11-10)
The owner's pick for the stretch's spare item ("Stretch Calls 11-10b"). `debug rockwear` lists each big rock whose gravity field, whole, reaches you, nearest first: about how many blocks it has, where its core block is and how far, how far its field reaches, whether the core block is there, gone or not loaded, the share left on record (`RockWear`), and its pull where you stand, worn and whole. With none in reach it says so and how many mined rocks the level has on record. It reads the record and the core block only; it measures nothing.

- `NaturalFields.readout`, `debug rockwear` in `ModCommands`, the row in `docs/debug-commands.md`.
- Test: `NaturalGravityGameTests.aMinedRockPullsLessAndNothingWithoutItsCore` now also reads the readout for the half-mined rock (core's place, "core block there", the share, the pull) and the ended one ("core block gone, 0% left"). One fault caught: a readout that ignores the record.

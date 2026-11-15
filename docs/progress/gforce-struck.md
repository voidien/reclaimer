## A rock that strikes a body reads on the G-force meter (2026-11-15, tests only)
- Closes the first of the "Not covered by a test" items of "2026-11-13: G-force, step 2a: the meter on the server": "the meter's call in `BodyCrash.struck` (the same one line as in `heard`)".
- `GForceGameTests.aRockThatStrikesABodyReadsOnTheMeter` (main suite, at 500,000 / 0): a real debris rock flies into a still Ship body at 10 blocks a second, and the meter reads its impact exactly as a crash of that speed does (`GForce.impact(0.5)`). A second rock, with the strike called off (`BodyCrashEvent` cancelled by the GameTest listener for a tagged player), reads nothing.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold, both in `body/BodyCrash.struck`): the meter's call gone ("a rock striking at 10 blocks a second read 0.0 g, not 125.0"), and the event's cancel ignored ("a strike at 10 blocks a second that was called off read 125.0 g").
- Docs: `docs/design/extension-points.md`, the `BodyCrashEvent` row, names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.

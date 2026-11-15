## A real turtle can't dig a rock a tug holds till it is let go (2026-11-15, tests only)
- Closes the known issue of "No mining while towed" (tug PR 2, 2026-11-13): "No test digs a held rock with a turtle; the bytecode says it posts the event."
- `CCRealTurtleGameTests.aRealTurtleCantDigARockATugHoldsTillItIsLetGo` (main suite, batch `cc_real_tow` of its own, since it sets the sweep's config as the tug tests do; rig at 527,000 / 230 / 3,500; turtle id 5,227,010): the tug tests' rig (`AsteroidTugGameTests.rig`, now package-private with `Rig` and `tugOf`) grabs a rock of 27 blocks. A real CC turtle with the Mechanical Drill is set on the rock's own ship, beside the middle of its far face, facing it. Its `turtle.dig()` while the tug holds the rock is answered `false` with "Cannot break protected block" (CC's word for a cancelled `BreakEvent`), and the block stays. The test lets the rock go, and the same turtle's next dig takes the block. Each dig's answer goes to a file of its own in the computer's folder, and the second dig waits for the test's `go` file; the waits call `CCRealComputerGameTests.pace()`. An `@AfterBatch` removes the two ships and puts the config back.
- **Seen to fail** (`tools/fault.py`): `TowedRocks.onBreak` without its cancel: "a turtle dug a towed rock: its dig said \"true nil\", and the block is Block{minecraft:air}". Let go, the dig answers `true nil`. The test logs both answers ("Towed rock:").
- Docs: `docs/design/plans.md`, the tug PR 2 line, names the test.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- The Station Core has two methods named `list`, ours (`StationPeripheral.list`) and CC's inventory one (the known issue of 2026-11-12). Both read the whole chest (`core.chest()`), so a test of which one a script reaches would only pin whichever CC puts last. Say which one should answer, and the other can be renamed or dropped, with a test.

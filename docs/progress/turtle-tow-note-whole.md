## Tests: the towed-rock turtle test reads its turtle's answer whole (turtle-tow-note-whole)

2026-12-10, a red `main` fixed at its root (GitHub run 48571862247 on 9d9964ce0, seed 2644075726): `aRealTurtleCantDigARockATugHoldsTillItIsLetGo` failed "a turtle dug a towed rock: its dig said "", and the block is asteroid_metallic". The block was whole: the test had read `held.txt` in the moment after the turtle's `fs.open` made it and before its write, for it waits only on the file being there.

## What was built
- The turtle writes each answer to `NAME.part` and moves it to `NAME` once closed, so the file the test waits on is whole when it is there; the leftover names are cleared with the others before the run.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- (n1210-cc-test-whole-files) About ten other CC GameTests wait on a file being there and then read it (`out.txt`, `win.txt`, `rest.txt` in `CCRealComputerGameTests`, `CCRealPocketGameTests`, `CCDataDiskGameTests`, `CCRelayModemGameTests`): the same race, not yet seen. A shared Lua `note` (write `.part`, then move) and a source check could close them all.

Not seen in a client: test code.

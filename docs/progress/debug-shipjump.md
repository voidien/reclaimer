## Jump drive PR 1: `debug shipjump` (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, rows `n1119l-jump-*`, answered 2026-11-19). Its first step, a debug tool to try a jump before the drive exists.

- `debug shipjump to <x> <y> <z>` and `debug shipjump by <x> <y> <z>`: the vessel nearest you jumps, its middle to a place or on by an offset, in this level, turned and moving as it was (`n1119l-jump-motion`: a jump keeps its speed). It says how far it went and its speed before and after. `debug/ShipJump` (`jump`, `jumpBy`, `Result`), through Sable's public `RigidBodyHandle.teleport`. The ship layer's precision corrector takes a jump as a move from outside and starts again from where the vessel lands.
- What is held in the vessel's frame or seated on it comes along (the spikes of 2026-11-19); what stands loose on its deck stays behind until PR 4 carries it. Nothing loads the far end yet.
- Tests: `ShipJumpGameTests.aJumpedDeckArrivesWithItsBlocksItsDriftAndItsHeldPig` (a deck with a Gravity Generator and a held pig, drifting at 2 blocks a second, jumps 3,000 blocks: there at once with its blocks, its drift and the pig on its deck).
- Docs: `docs/debug-commands.md`; `docs/design/ships-and-stations.md`, a new section "The jump drive", with the page's answers, the spikes and the plan of five PRs.
- Not seen in a client: what a pilot sees at a jump. A client check comes with PR 4, the jump itself.

The test's run (2026-11-20): the deck moved 1.95 0 3000.000 (its 2 blocks a second of drift for the second after, on 3,000 blocks of jump), at 2.0000 blocks a second before and after, the pig held at the deck's middle.

Seen to fail (`tools/fault.py`): with no teleport, "the deck is not 3,000 blocks on" (it drifted 2 blocks); with `jumpBy` going half the way, "the jump went 1500.0 blocks, not 3,000".

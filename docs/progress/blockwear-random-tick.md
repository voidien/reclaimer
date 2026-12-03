## Debug: `debug blockwear` says whether the block random ticks now (2026-12-03, blockwear-random-tick)
- From row(s): n1201g-randomtick-in-wear (answered Later; built under the standing yes for read-only debug aids when a stretch runs out of approved work, owner 2026-11-16: the UI redo's next step, the Control Panel, waits on its calls `n1203d-cp-*`)
- Closes: n1201g-randomtick-in-wear
- **Why:** weathering wears a block only on its random tick, so a block that never wears was a puzzle until `debug randomtick` was run on it as well.
- **What changed:** `debug blockwear` adds a third line, "Weathering wears it only on a random tick; random ticks now: yes, about once every 68 seconds (...)" or "no: " and every test vanilla's loop fails (`RandomTickReadout.wearLine`, through `BlockWearDebug.tickLine`). `RandomTickReadout.now(facts)` is the verdict `debug randomtick`'s second line already gave, taken out so both say it the same way. Its row in `docs/debug-commands.md` says so.
- **Tests:** `RandomTickReadoutTest.blockwearsLineSaysWhetherTheBlockRandomTicksAndWhyNot` (yes with how often, no with the reason); `BlockWearGameTests.debugBlockwearSaysHowHardACrashWearsABlockAndTriesOne` also reads the line for its vessel's hull and checks it against `debug randomtick`'s verdict for the same block.
- **Seen to fail:** 2 of 2 faults caught, each failure read (`tools/fault.py`): the verdict cut to a bare yes or no (the unit test), and the line without its weathering words (the GameTest: "the random tick line reads Random ticks now: no: the game rule randomTickSpeed is 0; ...").
- Not seen in a client: a server command's text, read through the GameTest.

## Decisions pending (for the owner)
- (n1203e-da-blockwear-random-tick) Decided alone (a debug aid): `debug blockwear` gains the random tick line, built from an idea answered Later under the standing yes for read-only debug aids. Why: read-only, touches no save; it reuses `debug randomtick`'s own verdict.

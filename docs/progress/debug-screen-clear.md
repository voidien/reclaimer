## `debug screen clear`: takes away what `debug screen` placed (n1113t-debug-screen, 2026-11-14)

The T14's own idea, approved on the ideas page ("removes the last block `debug screen` placed"). `debug screen NAME` leaves its block standing "until you break it", so a session of looking at screens left a Fabricator, a Probe Launcher and the rest of them about the test world, and breaking a made-up Fabricator by hand spilled its five stacks and refunded its jobs' dust. `/void_reclaimer debug screen clear` takes the newest block `debug screen` placed for the player away again, and says which (`DebugMenus.clear`, registered in `ModCommands` as a literal beside the screen's name).

- **Newest first, and it goes back.** `debug screen` remembers the last 16 blocks it placed for each player (a map in `DebugMenus`, nothing saved, forgotten when the server stops); each `clear` takes the newest one that still stands, so three placed screens are three clears.
- **Only what it placed.** A place that was broken, or built over (a stone put where the Fabricator was), is passed by: the block there is not the one that was placed, so it stays, and the next block back goes instead. A block in a chunk that is not loaded is kept, and its place is said.
- **No spill, no refund.** The block entity is removed first, so the made-up contents do not drop as items and no job's dust is refunded to anyone (a break does both: `FabricatorBlock.onRemove`).
- The server-stop listener that forgets them is named in `WarmRuns.SESSION_STATE`, as `WarmRunsTest` demands of every such listener, so a warm GameTest server forgets them between runs too.
- With nothing left it says so and returns 0. The list of `debug screen` (no name) says `clear` too; the count it returns is still of the screens.

Tests: `DebugMenusGameTests.debugScreenClearTakesAwayTheNewestBlockThatStillStands` (nothing placed: nothing done; a Station Core, a Gravity Generator and a Fabricator placed, and another player's clear takes none of them; the newest goes first and a cleared Fabricator spills no item; a sphere built over stays a stone and the Core behind it goes; with none left nothing happens; of 17 placed only 16 are remembered, so the first stays). The doc row in `docs/debug-commands.md`.

Shown to fail with `tools/fault.py` (7 of 7 caught, each by that one test): a place built over is taken away too, and the Station Core behind it stays; the block entity is left in place, so the Fabricator spills its output; the oldest block goes first; more than the last 16 are remembered (17 cleared); one player's clear takes the blocks of whoever has some; `debug screen` remembers nothing; the block is not removed.

**Known limit.** A Station Anchor that holds a ship (put in a ship's plot by `debug screen station_anchor <pos>`) is not announced as letting go (`ShipLetGoEvent`): its block entity goes before the block's own `onRemove` asks for it, which a break does not do. A debug Anchor in open deep space holds no station, so nothing is lost there. A block of the same kind put back by hand at a placed one's place counts as the placed one.

## Decisions pending (for the owner)
- **`clear` goes back through the last 16 blocks, newest first, and not only the last one.** The idea said "the last block"; with three screens placed in a session, three clears are what a person wants. The other way: it remembers one block, and an earlier one is broken by hand.
- **A place that was built over is passed by, and the next block back goes.** The other way: it stops there and says so.

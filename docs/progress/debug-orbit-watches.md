## Debug tools: `debug orbit watches` lists every orbit watch a level holds (2026-11-30)
- **What changed:** a new read-only command, `debug orbit watches`, lists every orbit watch of the level (`BlackHoleOrbits.watches`), wherever its vessel is, nearest its black hole's centre first, up to 40, after a line counting them and the vessels seen loaded at the last tick (or why there are none: no loaded vessel in a black hole's reach, or black holes off in the config). Each line says the vessel's standing ("not counted yet" before its first judged look), its run toward a change, the black hole it is watched round and how far from its centre, how many ticks ago its last look was and whether that look judged nothing (just arrived, or its body unread), what it was last told ("came into orbit", "left orbit (UNBOUND)" and so on, or "told nothing yet") and how long ago, and whether an edge took it since that look. A watch now keeps what it was last told and the tick, for this readout alone; nothing else reads it. Listed in `docs/debug-commands.md`. Built from the owner's briefing of 2026-11-29 ("the Later debug tools we would actually use"); it stacks on debug-orbit-pin-watch.
- Closes: n1129i-debug-orbit-watches
- **Tests:** `OrbitWatchesLineTest` (a watch in orbit with what it was last told; one not counted yet whose look judged nothing, named by its id with no name; an unread body, an edge that took it, and a watch told it left unbound). The GameTest `BlackHoleOrbitGameTests.aDeckInOrbitIsToldOnceInAndOnceOutUnbound` now also reads, from the command's lines, the deck in orbit as last told it came into orbit, and, gone out too fast, as counted in neither and last told it left orbit (UNBOUND).
- **Fault checks (`tools/fault.py`):** 4 of 4 caught, the baselines (the GameTest and the unit test) green: a watch never told it came into orbit ("debug orbit watches did not say the deck in orbit was last told it came in"); one told it left with no reason ("... the deck gone out unbound was last told it left so"); the line leaving out an edge that took the vessel (`anUnreadBodyAndAnEdgeThatTookItAreSaid`); and a watch not counted yet read as counted (`aWatchNotCountedYetWhoseLookJudgedNothingSaysSo...`).
- Not seen in a client: a chat readout of a debug command, read by its tests.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- None.

## Tests: real-reload, a GameTest helper that unloads a vessel and loads it again (2026-12-18, real-reload)

- `gametest/VesselReloads.reload(helper, steps, level, () -> vessel)` adds to a test's sequence a real unload and reload of a Sable vessel: it lets go of every forced chunk within `RestartTests.RELEASE_RADIUS` of the vessel, waits until Sable has dropped it and the chunk it stands in has unloaded (`RestartTests.unloaded`), forces those chunks again and waits until Sable has loaded it again as a new object with the same id and every block of it loaded. `reload.after()` gives the new vessel in a later step. Every wait is on a condition, up to the test's own timeout; a timeout names the chunk's tickets (`RestartTests.heldBy`, now package-visible). It is a harness class (`GameTestPlacementTest.HARNESS`).
- `VesselReloadGameTests.aVesselUnloadedAndLoadedAgainKeepsItsChestAndIsANewObject` (main suite, batch `vessel_reload` of its own): a vessel of an iron block and a chest holding 17 diamonds in slot 3 and 5 ender pearls in slot 20 comes back as a new object with the same id and name and the same stacks. It reads everything into locals, removes the vessel in a `finally`, then checks; an `@AfterBatch` removes it too if it is loaded.
- So a test of what a vessel keeps over an unload (orbit state, kept items) no longer needs a restart test's two servers: with GameTest chunk saves off, Sable still writes and reads the vessel itself (its blocks and block entities came back).
- Listed in `docs/debug-commands.md` ("Tests and merging"); the backlog line n1129h-test-real-reload is gone from `docs/debug-tools-backlog.md`.

Tests: the new GameTest, cold (passes in 5 game ticks: the GameTest server works on chunk tasks between ticks); faults 3 of 3 caught: the chunks never let go of (times out, naming the chunk), the unload skipped with the same object taken ("the same object"), the chunks never forced again (times out).
Not seen in a client: test-only, no player text.
- Old wording: none.
Closes: n1129h-test-real-reload

## Decisions pending (for the owner)
- (n1218h-da-reload-place) The helper sits at the root of `gametest/` as a harness class, beside `RestartTests` whose unload checks it shares, not in `gametest/ships/`.
- (n1218h-da-reload-release) It lets go of every forced chunk within `RestartTests.RELEASE_RADIUS` of the vessel, as `RestartTests.unloadOnly` does, rather than taking a list of chunks from the test: a forced chunk nearby would keep the vessel's chunk loaded, and a test can't easily know them all. The price is a batch of its own for each test that calls it.
- (n1218h-da-reload-waits) "Dropped" means both Sable no longer has the vessel and its chunk has unloaded; "back" means a new object with the same id and every block of it loaded (not ticking: a test that needs that waits with `PlotTicks` after).
- (n1218h-da-reload-leftover) A test that fails between the two waits leaves its vessel unloaded and kept by Sable (a `VR_LEFT_SAVED_VESSELS` line); the `@AfterBatch` removes it only when it is loaded, since an `@AfterBatch` cannot wait for a chunk to load. `tools/gametest.sh` clears Sable's saved vessels at each start.

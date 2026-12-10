## Debug: debug grid names the loaded drones out first (grid-out-loaded-first)

2026-12-10, a fix of a test that failed in a local verify (the aero suite of the debug-plot-entities ship): `GridDroneGameTests.everyDroneLinkedToTheDeckIsOnItsGridAGuestsIncluded` looked for its own drone among `debug grid`'s "out" rows, which name at most 12, in the drone index's order. Thirteen unowned drones that an earlier aero test left not loaded at 154000 211 3000 (StationGameTests' spot) came first, so the test's drone fell into "and 1 more out". GitHub's run on `main` passed it, its batches having met fewer leftovers.

- `debug/GridReadout.drones` names the drones out loaded first (a stable sort, so each group keeps the index's order): the ones by the player come before drones left far off, in a game as in the test.
- `docs/debug-commands.md`'s `debug grid` row says so.

## Tests
- The existing GameTest is the check; it now passes beside the leftovers. No fault check: the failure needs another test's thirteen leftover drones in the index first, which only the full aero suite's order gives, and a GameTest cannot add unloaded rows to the index (its writers are package-private) without a main-code change for the test.
- Left: the leftover drones themselves (unowned, not loaded, at StationGameTests' spot) are not taken down by the test that made them; the GameTest isolation reports do not list drone-index rows.

## Decisions pending (for the owner)
- (Decided alone: tools; row `n1210n-da-grid-out-loaded-first`.) The fix is the readout's order (loaded first), not a wider cap or a test-only filter, since a player near their deck also wants the drones by them named first.

Not seen in a client: chat lines of a debug command only.

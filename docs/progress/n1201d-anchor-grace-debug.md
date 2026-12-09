## Tooling: debug anchor shows the load grace left (2026-12-09, n1201d-anchor-grace-debug)

Closes: n1201d-anchor-grace-debug

- `debug anchor` adds "Waiting for its station: N ticks left" while a just-loaded Station Anchor waits for the station it was saved
  holding (`StationAnchorBlockEntity.graceLine`, the L100 load grace). Read-only: no save, network or gameplay change.
- Tests: `AnchorHoldGameTests.anAnchorLoadedBeforeItsStationWaitsForIt` now reads the line 20 ticks after load (between 1 and 90 left:
  it read 81, as 19 game ticks went by) and checks it is gone after the grace.
- Seen to fail (tools/fault.py, 2 of 2 caught): the line left out of `debugLines` (the 20-tick read fails); the line shown without the
  `waitsForShip` check (it still shows after the grace).
- Listed in `docs/debug-commands.md` (`debug anchor`); its backlog line deleted.
- Not seen in a client: a chat line of a debug command, read by the GameTest.
- Known issues: none.

## Decisions pending (for the owner)

- None.

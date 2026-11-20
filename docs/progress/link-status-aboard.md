## `link status` names the vessel a body left through its Uplink rides (2026-11-19)

The approved idea `n1119n-link-status-aboard` (the owner, 2026-11-19, the ideas page). A body left on a parked ship through its own Uplink rides it (uplink-rides-ship), but which vessel and where on it was only in the player file.

- `link status <player>` prints a second line for a link through the body's own Uplink (`debug/UplinkRideReadout`): the vessel ridden, by the first eight characters of its id as `debug ghosts` names one, the spot in the vessel's own blocks, and where that spot is now in the world, read as `BodyUplink`'s ride reads it. A vessel that isn't loaded says the body waits where it was last carried; a spot in a black hole's pull says the body waits at its last spot outside. A body left on no vessel says it stays where it was left. A shell's seat link has no such line.
- Tests: unit test `UplinkRideReadoutTest` (each of the four lines); the GameTest `UplinkModuleGameTests.aBodyLeftOnAParkedShipRidesItWhenItMoves` now runs `link status` after the deck moved and checks the line names the deck and its spot's new place.
- Seen to fail: 4 of 4 faults caught (`tools/fault.py`): the spot not carried by the vessel's pose, the command not printing the line (both by the GameTest), the black hole's pull line never chosen, a shorter vessel id (by the unit test).
- Not seen in a client: a chat line only, its text checked by the tests.
- Docs: `docs/debug-commands.md` (`link status`); `docs/approved-ideas.md` drops the row.

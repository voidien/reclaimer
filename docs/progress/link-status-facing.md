## Debug: `link status` names the facing kept on the vessel (2026-12-03, link-status-facing)
- From row(s): n1128o-link-status-facing (answered Later; built under the standing yes for read-only debug aids when a stretch runs out of approved work, owner 2026-11-16: the UI redo's next step, the Control Panel, waits on its calls `n1203d-cp-*`)
- Closes: n1128o-link-status-facing
- **Why:** a main body left through its own Uplink on a vessel keeps its facing in the vessel's frame since 2026-11-28 (aboard-facing), so it turns with the ship; until now only the player file held that facing, and checking the ride by hand meant reading it there.
- **What changed:**
  - `debug/UplinkRideReadout.lines(player)` (was `line`) gives, for a body left on a vessel, a second line after "Rides vessel": "Facing kept on the vessel: X Y Z in its own frame (yaw A, pitch B in it), on the vessel as it lies now yaw C, pitch D in the world." The yaw and pitch are the game's, read with `AboardFacing.world`; a vessel not loaded says the body keeps the facing it was last carried with, and a link with no facing (left before 2026-11-28, or one that couldn't be read) says the body keeps its facing in the world. Values a hair from zero read 0.0, not -0.0.
  - `link status` in `ModCommands` sends every line; its row in `docs/debug-commands.md` names the new one.
- **Tests:** `UplinkRideReadoutTest`, two new tests (five in all): a facing along the vessel's +z on a vessel turned a quarter about y reads yaw -90 in the world, a half-down look reads pitch 45, a vessel not loaded and a link with no facing each say so. `UplinkModuleGameTests.aBodyLeftOnAParkedShipRidesItWhenItMoves` now also reads the facing line after the deck's quarter turn and checks its world yaw against the link's.
- **Seen to fail:** 4 of 4 faults caught, each failure read (`tools/fault.py`): the world yaw read on an unturned vessel (the turned-vessel test), the near-zero angles left as they are ("-0.0"), the not-loaded wording changed, and the vessel's orientation dropped from the command's line (the ride's GameTest: "the vessel isn't loaded" where it looks along yaw 30).
- Not seen in a client: a server command's text, read through the GameTest.

## Decisions pending (for the owner)
- (n1203e-da-link-status-facing) Decided alone (a debug aid): `link status` gains the facing line, built from an idea answered Later under the standing yes for read-only debug aids, since the next redo step waits on its calls. Why: it is read-only and touches no save; the ride's GameTest now checks the facing it names.

## link docks: a dock's saved state in one command (L76 follow-up, the owner's answer n1128p-dock-readout, 2026-11-29)
- **What changed:** a read-only `/void_reclaimer link docks <player>` lists each frame the player's body is docked into, as the link state keeps it while the two fly as one: the frame's id and link number, the docked body's own health and the frame's own charge (which wait there), and the frame's own tether (its anchor, clipped or not, recalling, when the recall is ready) and effects (each with its level and seconds left, and one of a mod that has gone marked "can't be read: kept as saved"), which go back to the frame at the undock (L76).
- **Why:** a dock's saved state could be read only through a restart test or the player file.
- **Where:** `debug/DocksReadout` (new), `command/ModCommands` (`link docks`), `docs/debug-commands.md`.
- **Tests:** `DocksReadoutTest` (unit: no dock, a dock with a clipped tether, a recall cooling down, a known effect, a gone one and a lasting one, a frame with none, an unclipped recalling tether) and `DockingGameTests.aDroneDocksIntoItsMechAndLeavesWithNothingLost`, which now also reads `link docks` on the real dock: the frame's id, its anchor, clipped, and "minecraft:speed level 2, 120 s".
- The form (one frame a line, then its tether and its effects, the recall in seconds) is mine: row `n1129a-da-link-docks-form` on the Running page.
- Not seen in a client: a debug command's chat lines; the unit test holds their words.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.

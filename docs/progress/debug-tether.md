## Debug tools: `debug tether` reads a player's tether from the clip's side (2026-11-30)
- **What changed:** a read-only command, `debug tether [player]` (`debug/TetherReadout`), the player's side of `tether who <pos>`, which asks from the anchor's: the tether's clip as `link docks` writes it (where it is anchored, clipped or not, recalling, when the recall is ready), what stands at the clip's place (the block there and whether it is a Tether Anchor, or that its chunk is not loaded, so whether one stands there is not known) and the recall key (held for how many ticks, or not held; `RecallState` gains two getters for it). A clip to an anchor that is gone was read only by watching the winch. Built from this stretch's idea n1130a-debug-tether under the briefing's third item, the debug tools we would actually use, when the approved work had run out. `docs/debug-commands.md` says it.
- **Tests:** unit test `TetherReadoutTest` (no tether; a clip recalling with its place and the recall key held); GameTest `TetherWhoGameTests.tetherWhoListsEveryBodyAndSavedCopyKeepingAnAnchorAndStoresNothing` reads it for the player clipped to its anchor, then clipped to a place with no anchor, and for a player with no tether, before its check that the look stored nothing on that player.
- **Fault checks (`tools/fault.py`):** both baselines green; 4 of 4 caught: the recall key always "not held" (unit test); a clip where no anchor stands called a Tether Anchor ("debug tether does not say no anchor stands at the clip's place"); the tether read with `getData`, which stores a default ("the look stored a default on a player who had none"); and the clip's place left out ("debug tether does not say the player's clip").
- Not seen in a client: a debug command's chat lines, read by the tests.
- Decided alone (debug aid): page row `n1130a-da-debug-tether`.
- Closes: n1130a-debug-tether

## Decisions pending (for the owner)
- None.

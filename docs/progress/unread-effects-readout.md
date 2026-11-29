## A read-only `debug unreadable effects <player>`: the effects no mod can read that a player's bodies keep (a debug aid, decided alone, 2026-11-29)
- **What changed:** a new debug command, `/void_reclaimer debug unreadable effects <player>`, reads the effects no mod can read now (a gone mod's) that the player's bodies keep as saved: those waiting on the player for the worn body's next snapshot (the `unread_effects` attachment of `snapshot-unread-effects`, 93df2ec16), then one line for each saved copy the link holds, the main body's tag while linked and each outbox's body, with how many effects it keeps and the ones no mod can read, each as `link docks` writes an effect. Built from the review of `snapshot-unread-effects`: before it, a waiting effect could be seen only in a test or the player file.
- **Reads only:** attachments are read with `getExistingDataOrNull`, so a player with none stays with none.
- **Saved data:** none changed.
- **Where:** `debug/UnreadEffectsReadout` (new), `command/ModCommands` (`debug unreadable effects`), `docs/debug-commands.md` (after `debug unreadable <pos>`).
- **Tests:** `UnreadEffectsReadoutTest` (unit: nothing waiting is one line; the waiting list and each copy are read, only the unreadable named) and `UnreadEffectsReadoutGameTests.unreadEffectsReadsWhatWaitsAndTheSavedCopiesAndStoresNothing` (a player with a gone mod's effect waiting, a linked main body keeping a readable effect and a gone one, and an outbox keeping a readable one, reads all three right; a player with neither attachment reads "no effect waiting" and still has neither after the look).
- Not seen in a client: the only new text is a debug command's output.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- **`debug unreadable effects <player>`**, its name and its lines, is mine (a debug aid, decided alone under the standing yes for read-only debug commands): row `n1129b-da-unread-effects-readout` on the Running page.

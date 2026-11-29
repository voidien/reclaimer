## A read-only `tether who <pos>`: everything seen that keeps one tether anchor (a debug aid, decided alone, 2026-11-29)
- **What changed:** a new debug command, `/void_reclaimer tether who <pos>`, lists everything seen that keeps the Tether Anchor at a place (in the source's level) as its recall point, clipped or not, each with its tether as `link docks` writes it: each player online (the body worn now), the frames docked into their body (kept for the undock), the saved copies their link holds (the main body's tag while linked, each outbox's body, read from the `tether` key `BodySnapshot.save` writes) and every loaded body host by role, id and place. A first line names the place and the block there (or says its chunk is not loaded), a count says how many keep it and how many are clipped, and a last line says what it can't see: players offline and bodies in chunks not loaded. Built from the w72 work (`anchor-removed-offline`): which bodies a broken anchor frees (`link/ClipsFreed`), and which saved copies keep their clip (known issue `anchor-removed-saved-copies`), could be read before only in a test or the player file.
- **Reads only:** attachments are read with `getExistingDataOrNull`, so a player or body with none stays with none, and no chunk is loaded (the block is looked at only where its chunk is loaded).
- **Saved data:** none changed.
- **Where:** `debug/TetherWho` (new), `command/ModCommands` (`tether who`), `docs/debug-commands.md` (Remote control, after `link docks`).
- **Tests:** `TetherWhoTest` (unit: only what keeps this anchor is listed, the clipped are counted, and nothing keeping it says so) and `TetherWhoGameTests.tetherWhoListsEveryBodyAndSavedCopyKeepingAnAnchorAndStoresNothing` (a player, a shell, a docked frame, an outbox copy and the main body's saved tag, all keeping one anchor, are listed; a shell, a docked frame and an outbox keeping another anchor are not; a player with no tether and no link state still has neither after the look).
- Not seen in a client: the only new text is a debug command's output.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- **`tether who <pos>`**, its name and its lines, is mine (a debug aid, decided alone under the standing yes for read-only debug commands): row `n1129b-da-tether-who` on the Running page.

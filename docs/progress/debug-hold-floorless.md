## Tests, CI & debug tools: debug hold warns of a body with no deck under it (2026-12-11, debug-hold-floorless)

- `debug hold <targets> [up|park]` now says how many it held with no block of the vessel under them along their up, within 32 blocks (`ModCommands.deckUnder`, read only; the reply in `debug/HoldReply`): a hold with no field draws such a body through the vessel's frame without end. The mp-held-moved investigation lost its first hour to a repro that held a guest over empty space (idea `n1211w-idea-debug-hold-floorless`, built under the owner's standing yes for read-only debug aids).
- Tests: `HoldReplyTest` (2). Seen to fail with `tools/fault.py`: the warning given with no floorless body (the plain reply broken), and a park replied as a hold: 2 of 2 caught (`floorless-fault2.log` in the stretch's audit folder). An earlier run of 2 faults caught 1; its missed fault's edit was not kept, so it is not known which it was (likely `DECK_LOOK` changed, which the test reads rather than pins).
- Not seen in a client: a debug command's reply, read in the dedicated-server repro's console output only.
- Known issues: the deck check is not covered by a GameTest; it looks straight down the vessel's axis from the body's middle, so a body over the edge of a deck with a block beside but not under it is warned.

## Decisions pending (for the owner)
- n1211w-da-debug-hold-floorless-look (decided alone, yours to undo): the deck check looks 32 blocks down along the hold's up and only warns; the hold is still made, so a test that wants a floorless hold keeps it.

## `debug gravsync`: what the server last sent each player about gravity fields (2026-11-19)

The approved idea `n1119f-debug-gravsync` (the owner, 2026-11-19, the ideas page). Gravity sync is built (PRs 1 to 3), but what the server sent, on which tick and how often, was not readable anywhere; `/vrphoto fields` shows only the client's side.

- `space/GravitySync` keeps, beside each player's last list, the server tick it went on, the tick of the first list since the player came, and how many lists that makes (`Told`, now public, read through `GravitySync.told(id)`). A logout still forgets it.
- `debug gravsync [<player>]` (`debug/GravSyncReadout`): for each player online, or the one named, a first line (the last list's tick and how many ticks ago, its dimension, how many fields and far vessel places, how many lists since the first and the mean ticks between them), then a line for each field as sent (point or plane, its source in its vessel's own blocks or the world's, facing, reach or box, pull) and each far vessel's place. A player not yet sent anything is told so.
- Tests:
  - unit test `GravSyncReadoutTest`: the "nothing sent" line, the first line with one list and with five, and a field in the world, a box field aboard a vessel and a far place each on its line;
  - GameTest `GravityGameTests.debugGravsyncSaysWhatAPlayerWasLastSent`, through the real command: "nothing sent" before the player's first tick; after the empty list on coming and the one a Dense Core's field brings, two lists, the last a few ticks ago and after the first, holding the core's field where the core is.
- Seen to fail: 6 of 6 faults caught (`tools/fault.py`): the count of lists stuck at one, the first list's tick moved to each send's, the command printing nothing, the field's reach printed as its pull (by the GameTest), the ticks ago printed as the tick, the far places left off (by the unit test).
- Not seen in a client: chat lines only, their text checked by the tests.
- Docs: `docs/debug-commands.md` (`debug gravsync`); `docs/approved-ideas.md` drops the row.

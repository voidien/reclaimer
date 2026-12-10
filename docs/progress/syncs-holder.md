## Debug: debug syncs names who sent the busiest attachment (syncs-holder)

2026-12-10, a read-only debug aid under the standing yes (backlog row n1201g-syncs-holder).

- Closes: n1201g-syncs-holder

## What was built
- `debug/SyncCount`: each send is also put down to its holder (`Tally.sent(key, holder, bytes)`, `Tally.holders`); a report's `Result.holders` lists every attachment's holders, and its lines name the top 5 of the busiest attachment after the rows ("Who sent X the most: 5 of its 7 holders, the most bytes first", then "  NAME: N sends, B"; "Who sent X: one holder" for one). A holder is named as `SyncCount.holderName` reads it: an entity by name, type and id, a block entity by type and place, a chunk, a level.
- `mixin/AttachmentSyncCountMixin`: the send hook passes the holder it already had. Nothing sent changes.
- Tests: `SyncCountTest` (the holders' order and count, and the lines); `SyncCountGameTests.aWindowCountsEachSyncWithItsBytesAndNothingAfter` checks that the player's seven energy sends are put down to the player alone, by its id, and that the busiest attachment's holders are named when the energy is the busiest.
- The `debug syncs` row in `docs/debug-commands.md`; the backlog line is gone.

## Decisions pending (for the owner)
- (Decided alone: tools; row `n1210n-da-syncs-holder`.) The table is shown for the busiest attachment only, always (even with one holder), rather than only when one attachment's sends dwarf the rest: a threshold would be a number to tune, and one line costs nothing.

Not seen in a client: a debug command's chat lines, checked by the unit test.

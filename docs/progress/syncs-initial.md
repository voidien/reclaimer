## Debug: debug syncs counts first syncs too (syncs-initial)

2026-12-10, a read-only debug aid under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1201g-syncs-initial

## What was built
- `mixin/AttachmentSyncCountMixin` gains a hook at the return of NeoForge's `AttachmentSync.syncInitialAttachments` (a player's first sync of a holder: joining, a respawn, starting to track an entity, a chunk coming into view), handing the payload's already encoded bytes to `debug/SyncCount.firstSync`. Nothing sent changes; with no window open the hook reads one field.
- `debug syncs`' report gains one line after the attachments, "First syncs (joining, respawning, starting to track a holder): N sends a second, X a second; N sends, X, X a send, all of a holder's attachments in each", or "No first syncs ...". A window with first syncs only says "none sent by a change" over it. First syncs stay out of the attachments' rows and the header's sums: one packet carries every attachment of its holder, so it has no single attachment to go under. `SyncCount.Result` carries `firstSends` and `firstBytes`.
- The `debug syncs` row in `docs/debug-commands.md` says so; the backlog line is gone.

## Tests
- `SyncCountTest`: the first-syncs line's rates and sums, and a window of first syncs only; the footnote lines updated.
- `SyncCountGameTests.aWindowCountsEachSyncWithItsBytesAndNothingAfter`: inside the window, NeoForge's own `syncInitialEntityAttachments` of the test player (kept, not sent) is counted, at least its bytes (other first syncs, chunks still coming into the new player's view, may fall in the window too).
- Faults (`tools/ship.sh --faults`): the hook's count dropped, its bytes not added; both caught.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): first syncs are one line apart from the attachments' rows rather than split by attachment, since a first sync's bytes are one encoding of every attachment of its holder, and splitting them would mean encoding again.

Not seen in a client: chat lines of a debug command, read by the GameTest.

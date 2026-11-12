## A debug lag for Replicator syncs (i187, 2026-11-12)

- **What:** `/vrphoto synclag <ms>` holds each Replicator sync back that long before the client sees it (0 to 10000 ms; 0 is off; no number reads it back), so the races a slow link makes on the Replicator screen can be tried by hand and in client tests.
- **How:** `ReplicatorSync.read` asks a client hook (`ReplicatorSync.clientDelay`, installed by `VoidReclaimerClient`); when the hook holds a sync, `read` gives NeoForge the old data back, and `client/debug/ReplicatorLag` sets the new data on the player itself and tells `ReplicatorData.clientSyncListener` on the client tick the delay runs out (so milestone toasts wait too). The queue is `client/debug/SyncLag`: first in, first out whatever the delay is changed to (`SyncLagTest`).
- **Never held:** a first sync, and a sync that finds no data on the client; either drops what waits, since it is newer and whole. Leaving the world turns the lag off.
- **Not delayed:** what the client sends, and every other sync (body, dust, inventory). Only the Replicator's data lags.
- A row in `docs/debug-commands.md`.
- **Seen in the client:** with `synclag 5000`, Ctrl+Enter on a Body Blueprint left the queue at 0/5; six seconds later it read 1/5 with the job under way.
- **The same PR** writes the full CI's result into `HANDOFF.md` (green on 9e5aa54b in 1157 s) and starts the merge counter again.

## Ideas for the owner

- **The same lag for the body and dust syncs** (`/vrphoto synclag` taking a kind): the Body tab reads `BodyData`, which this lag does not hold, so a race between a body change and a queued design can't be made with it yet.

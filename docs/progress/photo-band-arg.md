## Debug: /vrphoto blackhole takes an optional band (photo-band-arg)

2026-12-10, a read-only client debug aid under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1201d-photo-band-arg

## What was built
- `/vrphoto blackhole <out> <edge> [band]` (`client/camera/PhotoScript.madeUpBlackHole`): the optional `band` is the made-up hole's inner band's outer side, in blocks from its middle, as the server's `BlackHoleNearPayload.band` is; `0` is a server that wears nothing, so a client look can show the black hole rows with wear off without a config change. Left out, the band is the usual twice the edge, as before. The two forms share one helper.
- The `blackhole` row in `docs/debug-commands.md` says so; the backlog line is gone.

## Tests
- Client only, so no GameTest reaches it; it compiles, and the made-up payload goes through the same `ClientBlackHole.onMadeUp` as before with only its last number given.
- No fault check: no automated test of a client command to break.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): `band` is in blocks from the middle (the payload's own unit), not a multiple of the edge, so a reading can be matched to a datapack's `inner_band` times its edge by hand.

Not seen in a client: a debug command's new number only; the rows it feeds are unchanged.

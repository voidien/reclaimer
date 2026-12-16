## Tests: `TestPlayers.record` returns a recorder with the right waits on it (2026-12-16, test-recorder)
- **Why:** the owner's "Build it" on n1216b-idea-test-recorder: `record` gave a bare list, so the racy "some payload sent matches" check was the easy one to write and `untilLastSent` had to be known by name.
- **What changed:** `TestPlayers.record(...)` returns a `TestPlayers.Recorder`: `lastSent(Kind.class)`, `untilLastSent(helper, Kind.class, timeoutTicks, what, test)` (the ci-wait-helper wait, unchanged: it fails at its timeout through `helper.testInfo.fail` and counts ticks from its first try), `all(Kind.class)` (a copy, oldest first), `count(Kind.class)`, `clear()`, and `everySent()`, the raw live list for a test about the order across kinds. The static `TestPlayers.lastSent(list, ...)` and `TestPlayers.untilLastSent(helper, list, ...)` are gone.
- **Callers moved:** every caller of `record` (42 test classes, both suites): a size is now a `count` of the recorded kind, a `get(i)` with a cast an `all(Kind.class).get(i)` or `lastSent`, a list equality an `all(Kind.class).equals(...)`; each recording holds the kinds it held before, so every check reads the same payloads as it did. Helpers that took a `List<CustomPacketPayload>` take the recorder. Only `GravityGameTests.sends`, which counts by payload type across two kinds, reads `everySent()`.
- **Tests:** `LastSentWaitGameTests` keeps its proof of the wait and now also checks `all` (order, kind), `count` (another kind not counted), `everySent` and `clear`. Seen to fail: 5 faults (last read as first, `clear` doing nothing, `count` counting every kind, `all` reversed, the wait's timeout off by one).
- The `gametest` skill's "What the client holds now" says how to read a recorder.
- Not seen in a client: a test helper only.
- Closes: n1216b-idea-test-recorder

## Decisions pending (for the owner)
- (n1216b-da-recorder-raw-list) Decided alone: the recorder keeps a raw list reader, named `everySent()`, not a `List` it implements: a test about the order across kinds still needs one, and the long name keeps it out of the way of `lastSent` in autocomplete.
- (n1216b-da-recorder-all-copy) Decided alone: `all(Kind.class)` returns a copy at the time of the call, not a live view: a test that read it twice compares two moments, as the callers' `subList(before, size)` did.

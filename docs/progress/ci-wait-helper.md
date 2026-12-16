## Tests: a wait for the last payload a test player was sent (2026-12-16, ci-wait-helper)
- The owner's yes on row n1215l-idea-ci-wait-helper. `TestPlayers.untilLastSent(helper, got, Kind.class, timeoutTicks, what, test)` is a wait for `thenWaitUntil`: it holds until the LAST payload of that kind in a `TestPlayers.record` list passes the test (what the client holds now, not some payload once sent), and fails the test outright `timeoutTicks` after its first try, naming what it waited for and the last one sent. `TestPlayers.lastSent(got, Kind.class)` reads that last one. The race behind realhud-wait (a check on a panel sent a tick before the program's last put) is now one call to get right.
- Moved onto it: every client wait in `CCHudLinkGameTests` (the whole panel, the panel after a reboot, after a broken computer, both waits of the Link test) and the two "told to clear" waits of `CCDisplayGameTests`. A wait that checked the server's state and the client's together is now two waits, the server's first, so the client's timeout counts from when the server's side holds. `GravityGameTests`'s far-vessel waits (aero) keep their own reads: they also count sends.
- `LastSentWaitGameTests` (debug) proves the wait: it does not pass on the first payload sent or on another kind sent after it, gives up at exactly its timeout and not a tick before, and passes once the last one matches.
- Not seen in a client: a test helper only.
- Closes: n1215l-idea-ci-wait-helper

## Decisions pending (for the owner)
- (n1216a-da-ciwait-timeout) Decided alone: the moved waits give the client 100 ticks once the server's side holds: a panel goes out at the end of the tick it changed in, so 100 is generous and still fails well inside the tests' 900.
- (n1216a-da-ciwait-class) Decided alone: the wait picks payloads by class, not by `CustomPacketPayload.Type`: it gives a typed predicate with no cast, and a record list can hold several kinds.

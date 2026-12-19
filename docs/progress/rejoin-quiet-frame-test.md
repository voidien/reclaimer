## Tests: rejoin-quiet-frame-test, a GameTest of a hovering guest whose frame the server dropped while quiet (2026-12-19, rejoin-quiet-frame-test)

The GameTest rejoin-quiet-frame's note said could not be staged: a test player's client moves can be fed (`connection.handleMovePlayer`, as the quiet-client test does), so `BlackHoleCatchUpGameTests.aHoveringGuestWhoseFrameTheServerDroppedWhileQuietIsWrittenDownAboard` has a guest report its place 2 blocks above a flying deck each tick, go quiet, and stay quiet until the server drops their frame (`flight.shipFrameRange` lowered to 3.5 blocks for the test, back to its default at its end and in the batch's restore): logged out then, they are written down aboard the deck at the place their client last reported.

Faults: 1 in `~/Projects/reclaimer-audit/solo-1218/rejoin-quiet-frame-test/faults.txt` (no frame from the report), caught.
Not seen in a client: a test only.

## Decisions pending (for the owner)

- None.

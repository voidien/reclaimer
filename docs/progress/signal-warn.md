## A weak signal warns before the link is lost (i023, 2026-11-12)

- `link/SignalMath.weak(strength, below)`: under the line and still held; a lost signal (0) counts down instead.
- `client/hud/StaticLayer.java`: a steady amber "SIGNAL WEAK: n%" at the countdown's place while a link is weak. Client only:
  it reads `LINK_SIGNAL`, which the bars already use; no payload and no saved data, so no reviewer (the owner's answer).
- Client option `signalWarnBelow` (0.15, 0 to 1; 0 never warns), named in `ConfigNames`; lang key `hud.void_reclaimer.link.weak`.
- Test: `SignalMathTest.aWeakSignalIsUnderTheLineAndStillHeld`; with the "still held" check removed, "1704 tests completed, 1 failed".
- The owner chose "by signal strength" over a time ahead (2026-11-12). i023 is off `docs/approved-ideas.md`.

## Known issues

- Seen in the client only with the check forced on (a hot swap, since undone): the words, the colour and the place. Not seen
  at a real weak signal: in the test world the seat is at a station, the link held past 4,000 blocks and the edge was not
  found in the time; nor together with the static, or at other GUI sizes.
- At a station's seat the static band is narrower, so the warning's stretch of space there is short.

## Ideas for the owner

- A debug command that sets the link's signal for a minute (`link signal <player> <0..1>`) would make the static, the bars,
  this warning and the countdown checkable in seconds; finding the range edge by teleport took most of this item's time.
- `link spawn` shells did not appear in the seat's picker (eight rows, no scroll seen), so a fresh seat could not link to one.
  Worth a look: either the picker cuts its list at eight or a spawned shell is not on the player's list.

## Decisions pending (for the owner)

- **i023, the line is 15% of signal strength.** Taken alone as the number named in the question. It is a client option, so a
  player can move it; other ways: 25% (one bar), or tie it to the last bar turning red.
- **i023, no sound and no flash.** A steady amber line only. The other way: a soft tone once when it first shows.

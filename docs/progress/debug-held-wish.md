## 2026-11-19: `debug held` says what a held mob means to do
**What:** the approved idea `n1119c-debug-held-wish` (the owner's yes, briefing of 2026-11-19), from the held-jump-nudge look: a held mob goes where the hold moves it, so a look at a held rabbit showed it stood still but not that it tried to hop.
- Closes: n1119c-debug-held-wish

**Built:** for a held mob, `debug held` adds a line `wants: speed S, forward F, sideways X, jumping yes|no`, with `, moving to (x, y, z)` while its move control has a target (`HoldReadout.wish`). The speed is what its move control set; forward and sideways are its push this tick; the jump flag is read through `LivingEntityJumpingAccessor`. Docs: `docs/debug-commands.md`, `debug held`.

**Tests:** GameTest `DebugReadoutGameTests.debugHeldReadsAHold` sets the held pig's speed, push and jump just before the read and checks the line.

Seen to fail (`tools/fault.py`, 2 of 2 caught): the wish line left out ("debug held did not say what the held pig means to do"); the jump always read "no" (the same).

Not seen in a client: a server command's text, read by the GameTest.

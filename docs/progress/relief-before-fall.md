## 2026-12-24: a passenger who hovers over the deck is no longer set down under the ship (`relief-before-fall`)
- **A fault found in the last two-player run:** on the first crossing to Earth the passenger ended on the ground under the ship. Each tick the server moves its copy of a player by its own falling speed and then puts it back where the client has it. `BodyHarm.relieve`, which moves a body stuck in blocks, looked in between: the passenger hovered about a block over the deck, the server's copy was up to 1.8 blocks lower, in the hull, and was moved off it twice.
- Relief now looks before the body's tick (`PlayerTickEvent.Pre`), where its place is its client's.
- Test: `BodyHarmGameTests.aBodyIsLookedAtBeforeItsTickMovesItNotAfter`.
Not seen in a client: a run with two real clients on a pack with this comes next. The one miss was read from both sides' traces (`reclaimer-audit/solo-1224/people/miss-run6`).

## short-jump-no-g-force: a vessel's short jump is no G-force for those aboard (2026-11-27)

From the known-issues sweep of 2026-11-27, and row `n1127e-short-jump-g-force` of the Running Decisions page, which was read from the code and not seen. A probe GameTest showed it: a jump drive's jump of 10 blocks killed the pig floating in the hull (125 g; a mob's limit is 30) and the seated pilot's meter read 125 g, by the drive and by `debug shipjump` alike. A move of over 16 blocks a tick is taken for a teleport, a shorter one read as flight, and a jump fires no teleport event for what it carries. Built alone as a fix of a death by a bug, the owner away; the row stays open for the rest (a shortest jump is still the owner's call), and reverting this is one PR.

- `flight/GForceMeter.carried(level, box)`: everything in the hull's box that feels G-force has its track started again at every step for three ticks (`GForceTrack.carried`), since one seated or held aboard is may be carried a tick or two after the vessel itself is moved (in the GameTest it came by the next tick; the three ticks are a margin). Called by `ship/jump/Jumps.jump` and `debug/ShipJump.jump` before they move the vessel.
- The cost: a real jolt in the three ticks after a jump reads nothing for those aboard.
- Not saved (the track is a plain attachment), nothing sent to a client.
- Tests: `JumpGoGameTests.aShortJumpIsNoGForceForThoseAboard` (spot 571_000: the drive's jump of 10 blocks, then the debug jump of 10 more, a loose pig and a seated pilot); `GForceTrackTest.whatAJumpCarriesReadsNothingWhicheverTickTheMoveComesIn`, `aMovePastWhatAJumpCarriesReadsAgain`.
- Docs: `docs/design/plans.md` (G-force, "Built so far"); the known-issues line is narrowed to a `/tp` of a ship.

Faults caught: 3 of 4 (the call out of the drive's jump: "the drive's short jump hurt the loose pig, or its meter read it ... pig alive false health 0.0 of 10.0"; out of the debug jump: "the seated pilot's meter read the debug jump"; the three ticks cut to the jump's own: "a 10-block move 2 ticks after the jump read as flight at tick 7 ==> expected: <0.0> but was: <125.0>" in the unit test. Not caught, and left so: `CARRIED_TICKS` 0 passed the GameTest, since there the move reached the pig and the seated pilot by the next tick and the one reset at the jump was enough; the three ticks are a margin for a later carry that only the unit test holds.)

Not seen in a client: a server rule; the GameTest runs the real drive, the real debug jump and a real pig. A real player's body at a Helm was not flown through it: the test's pilot read 125 g before and nothing after, and its body is harmed by the same reading.

Known issues: the line on a moved ship is narrowed, not closed (a `/tp` of a ship).

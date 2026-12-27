## 2026-12-26: a roped pair's fast jump is judged before its decks meet (`rope-jump-spool`)
- `aRopeHoldsThroughAFastVesselsJump` failed in another branch's full check: its decks met 2 ticks after the jump, and the test needs 3. The rope does not draw its two decks together at one pace in every run (0.3 to 0.6 blocks a tick, 20 ticks long), so in that run they were 7 blocks apart at the jump where other runs had 8.4. The jump now spools for 8 ticks in this test and not 20, so the decks are still about 12 apart when it goes.
- Tests only: nothing in the game changed. Seen to fail: 2 of 2 faults, a hull set down 1.5 blocks off and one given 8 blocks a second.
- Not seen in a client: a test.

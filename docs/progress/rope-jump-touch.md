## 2026-12-23: a jump test no longer fails when its two decks touch (`rope-jump-touch`)
- `aRopeHoldsThroughAFastVesselsJump` failed once in a full check. Its rope draws two decks, five blocks wide, together at about half a block a tick; in that run they met six ticks after the jump, and the test wanted them to go on through each other. Runs that passed came within a tick or two of it.
- Their motion to each other is now judged only while their middles are over 6 blocks apart, which has to be at least 3 ticks, and the fewer the ticks the less they may be off. The rope, the chain and the speed are still judged at the end.
- Tests only: nothing in the game changed. Seen to fail: 2 of 2 faults, a hull set down 1.5 blocks off and one given 8 blocks a second.

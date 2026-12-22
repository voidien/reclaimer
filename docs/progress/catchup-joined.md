## 2026-12-22: An orbit's catch-up leaves a roped or sprung ship where it woke (`catchup-joined`)
- A ship that wakes near a black hole after time away is moved on along its orbit, one hull at a time. A ship joined to another by a rope, a spring or a docking connector more than a block off touched nothing, so it was moved alone and the joint was stretched over the whole way. It now stays where it woke, as a clamped or towed one does (the owner's answer n1129j-catchup-joined), for the same reason `JOINED`; so does one tied to a block of the world.
- The question asks Simulated's own list of joined hulls (`ship/jump/JoinedHulls`, the jump's), at each look at a vessel behind, after the cheaper ones.
- The known issue `catchup-leaves-roped-hulls` is closed.
- Tests: `aDeckRopedToAnotherVesselStaysWhereItWoke` (two decks 14 blocks apart on one orbit, a rope between them, one woken 10 seconds behind: it is not moved, and the outcome is `JOINED`). Seen to fail with the question for joined hulls taken out: the deck was moved on 98 blocks.
- Not seen in a client: nothing new is drawn or said.
- Left: moving the whole chain along its orbit, as a jump moves it, is not built; the approved rule is that a joined vessel stays.
- Left: a rope connector whose other end was broken while its hull was not loaded reads as tied, so such a ship stays where it woke too (known issue `jump-tied-by-lost-rope-end`).

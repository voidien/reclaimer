## A drone that carries what can't be read says so (2026-11-19)

The approved idea `n1117e-drone-results` (the owner, 2026-11-19, the ideas page): "this drone carries something that can't be read" and "a hop from a drone body" both said "not a shell".

- A new `Links.Result.CARGO_UNREADABLE` ("that drone carries something that can't be read (a missing mod?), so it stays a drone"): a link or a hop to a helper drone whose stack can't be read is refused with it, where it said `NOT_A_SHELL`. A gone, removed or stale drone still says `NOT_A_SHELL`.
- The second half is built already: a hop from a drone body has been allowed since drone takeover 2c, and one with a main body that can't be read says `HOME_UNREADABLE`, as the wake does (`DroneHopGameTests.aHopFromADroneWithAnUnreadableMainBodyIsRefused`). Nothing in a hop from a drone body says "not a shell" now.
- Test: GameTest `DroneHopGameTests.aDroneCarryingWhatCannotBeReadStaysADrone`: a hop to such a drone and, after the wake, a link to it are each refused with `CARGO_UNREADABLE`, the link unchanged and the drone left in the world. `LinkResultWordsTest` holds the words.
- Seen to fail: 2 of 2 faults caught (`tools/fault.py`): the link's check for an unreadable stack cut (the link went through), the hop's cut (the hop went through).
- Not seen in a client: one line of chat, its words checked by `LinkResultWordsTest`.
- Docs: `docs/approved-ideas.md` drops the row.

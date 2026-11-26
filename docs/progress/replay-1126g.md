## Two of the sneaking uses left out of a flying body's reach, seen in the client (2026-11-26, `replay-1126g`)
Docs only. A check after `sneak-use-three-more`, in a copy of the replay's save (deleted after), with real keys; each step logged "A CHECK, NOT PLAY" in the replay's notes.

- A Helper Drone item by a give, in the hand: flying, Shift held and a use in the open released the drone. The item's sneaking use should have set its collect point (`HelperDroneItem.use`).
- The released drone, an empty hand: a Shift-click on it did not take it back as an item (`HelperDrone.interact`), flying or with the thrusters off by debug command. The drone stayed and the hand stayed empty. Why the thrusters-off click fails too was not found.
- Not looked at: a shell scrapped by a sneaking click, a Body Blueprint saved over by a sneaking use.
- The line in `docs/known-issues.md` now says what was seen.
- The full CI ran green on d54a1bf66 on the Omen (1185 s; reset d48712f44). The T14 stopped its own run on bdb9f0796, which that commit contains.

## Decisions pending (for the owner)
- (n1126e-sneak-key-in-flight) A released Helper Drone cannot be taken back with real keys, and its item cannot set a collect point in flight. Fix the two as the tagged blocks were fixed, build one rule for the sneak in flight, or leave it? Default: nothing built.

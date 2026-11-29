## A parked big body climbs no ladder, a shell's as a player's (2026-11-29)
- **What changed:** since `held-mob-climbs` a held mob's move runs the ladder climb, and a parked big body that isn't a player (a shell or a mirror parked on a deck) moves by that same path, so one whose feet were in a ladder's block would have had its fall capped at 0.15 a tick and its fall forgotten, and been sent up the ladder at 0.2 when pressed against anything. A parked player never climbed: its walk skips the climb ("a parked big body doesn't walk or climb: it falls to its deck and rides"). Now `Holds.climbing` itself says no for a parked big body (`Hold.big()`), so both paths and `debug held` agree; `debug held`'s ladder line says "no climb: a parked big body climbs nothing".
- **Saved data:** none changed.
- **Where:** `space/hold/Holds` (`climbing`), `space/hold/HoldReadout` (`ladder`).
- **Tests:** GameTest `HeldPlayerGameTests.aParkedBodyClimbsNoLadder`: a Shuttle shell parked with its feet in a ladder's block reads "no climb: a parked big body climbs nothing", and the same shell held as a body of one box reads that it climbs it.
- **Faults:** 1 of 1 caught: the parked check left out of `Holds.climbing`, the parked Shuttle reads "it climbs it".
- Not seen in a client: a debug command's chat line, read in the GameTest.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None: the held player's rule, now the shell's too.

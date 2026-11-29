## debug held says why the hold rule doesn't take a body nothing holds (a debug aid, decided alone, 2026-11-29)
- **What changed:** `debug held` said only "not held" of a body nothing holds, so a Mech left floating by a wall (known issue L33: "not held", "HOVER", "0.0 b/s") or a mob that should stand on a deck had to be explained from the code. On the server it now gives one more line, `  not taken: ...`: the hold rule's own steps (`Holds.decide`) asked in its order and read only (`Holds.whyNot`), its first match: the config `gravity.holdBodies` or the dimension, why no field may take it (each of `eligible`'s rules: tagged `#void_reclaimer:never_held`, not alive, riding, in a fluid, carried by another mod, a body's mirror, a spectator, flying as in creative, asleep, its thrusters engaged, or not a living thing, item or XP orb), a field that would park a big body where it doesn't fit whole, how many fields reach it but pull it to no face, "no field reaches it", or what takes it on the next pass (a field, with the frame, face and pull; its Mag Boots; a spinning ship's pull). A body whose saved hold waits for its ship says that instead, as before.
- **Left:** it posts no event, so an addon that refuses `BodyHoldEvent.Enter` is not seen (known issue L34). It copies `decide`'s order, so a change to the rule needs the same change there (it sits just above `decide` for that).
- **Saved data:** none; read only.
- **Where:** `space/hold/Holds` (`whyNot`, `notEligible`, `frameName`), `space/hold/HoldReadout` (`lines`).
- **Tests:** GameTest `DebugReadoutGameTests.debugHeldReadsAHold`: a pig 30 blocks from the deck's field reads "no field reaches it", one just set down in the field "a field takes it on the next pass" with the deck's name and face, and one there riding a boat "no field may take it: it rides something"; `debugHeldListsTheWaitingAndNamesWhatCarries`: a carried pig reads "another mod carries it (flag ...)", and the waiting pig still reads its one line.
- **Faults:** 4 of 4 caught: the line left out, the riding rule left out of the reasons, the frame's name left out, and the carrier left out of the carried pig's line.
- **Decided alone:** row `n1129c-da-debug-held-why-not` (a debug aid, the standing yes for read-only debug commands and the decide-and-log trial).
- Not seen in a client: a debug command's chat lines, read in the GameTests.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.

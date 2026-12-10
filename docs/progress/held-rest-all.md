## Debug: `debug held rests` and the rest's sections in `debug held` (held-rest-all)

2026-12-10, debug tools under the owner's standing yes for read-only debug commands (both ideas answered "Later" on the Running page; listed together in `docs/debug-tools-backlog.md`).

Closes: n1201g-held-rest-all, n1201g-held-rest-sections

## What was built
- `debug held rests` (`HoldReadout.rests`): a count of the parked big bodies held in the dimension and how many are at rest, then one line each: name, place, frame and its `debug held` rest line (at rest and how many answers, or not and why).
- `debug held`, for a parked big body at rest: the sections its rest reads (`RestSweep.sections`), its ship's and the world's, each with section coordinates and its count of block sets as kept and now ("not loaded", "loaded anew"), the one at the place of the section that woke its last rest marked; and, once a section's change has ended a rest, which section that was and its count then.
- How it stays read only: `RestSweep.miss` already found the first section that differs (its walk stopped there); that walk now gives the index back instead of false (`walk` returns -1 or the index, same work), and only on a miss of the frame's or world's blocks, as a rest ends, the section is noted (`RestSweep.Woke`) and copied to `Hold.restWoke` next to `restEnded`, which nothing but the readout reads. No per-tick write, nothing saved or sent. Section coordinates are worked out from the index only for the readout (`sectionAt`).

## Tests
- `HoldReadoutRestTest` (unit): the section lines with the mark, "loaded anew" and "not loaded", no rest and the waking section, the rests count and a body's line.
- `ParkedRestGameTests.debugHeldSaysWhetherAParkedShuttleRestsAndWhy` (GameTest, extended): `debug held rests` names the Shuttle that rests as at rest and its twin as never resting; after the stone set in its reach, `debug held` lists the sections its new rest reads, each loaded with its kept count, and marks the ship section the block was set in as the one that woke it, with its count changed.
- Faults (`tools/fault.py`), 6 of 7 caught: the waking section not noted, a body at rest left out of the list, the not-at-rest count wrong, "loaded anew" misworded, the section's y and its x worked out wrong: caught. Not caught: the waking section noted as the walk's first (index 0) instead of where it stopped, because in this scene the block's section is the walk's first; the x fault (a wrong place for every section but the first) covers the index math instead.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): `debug held rests` lists only parked big bodies (bodies of one box never rest), sorted by name, in the asking source's dimension.
- Decided alone (tools, tests and debug aids): the waking section is noted on the hold (`Hold.restWoke`, not saved) as the rest ends, since the rest it belonged to is dropped then; the mark in the list is by place, as the new rest reads its sections anew.

Not seen in a client: a debug command's chat lines, read whole by the GameTest and the unit test.

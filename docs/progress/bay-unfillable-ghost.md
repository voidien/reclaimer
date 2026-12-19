## Ships: bay-unfillable-ghost, the Repair Bay is done without ghosts it can't reach (2026-12-19, bay-unfillable-ghost)

A fix of the known issue `bay-work-unfillable-ghost-working` (crash plan PR 8's review): a ghost that reaches the hull only through a ghost Create can't place was counted as left but could never be filled (a ghost goes back only beside a block of its vessel), so the bay read working for ever while doing nothing, and never let the vessel go.

- `station/BayWork.leftOut` (from `bay-ghost-box`): also leaves out each ghost the bay can't reach, found outward from the hull through ghosts it can put back (placeable from items, loaded, landing inside the box and in an empty cell). Left out, it is neither work nor counted as left, so the bay is done without it. The vessel's ghosts are read once a tick, at the first ask.
- `helper/RepairWork.placeable`: Create places the state from items alone.
- CC `getWork`'s `ghosts` leaves them out too (`docs/CC_PERIPHERALS.md`, the ROM help); the design doc's bay-work item says so.
- No saved data, packet, event or config change.

Tests: GameTest `BayWorkGameTests.theBayIsDoneWithoutGhostsItCanNotReach` (an arm of three platings lost, the middle ghost made an end gateway's: the plating beside the hull put back, the bay done, the two past it still ghosts; the one it can't place lies beside the one it puts back, so a search stepping through it is caught).
Faults: 2 in `~/Projects/reclaimer-audit/solo-1218/bay-unfillable-ghost/faults.txt` (the reach ignored; ghosts Create can't place counted as a way through), caught.
Not seen in a client: no text or picture changes but the CC help line.

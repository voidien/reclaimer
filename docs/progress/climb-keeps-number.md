## 2026-12-22: Remote control, swapping between your bodies uses no new numbers (`climb-keeps-number`)
- Each climb into a parked body gave the body left a new number on the pickers, one higher every time, so after ten swaps between two bodies the one parked was number 11. Now the body left takes the number of the one climbed into, and every other body keeps its own.
- A body that is lost still keeps its number to itself, so a new one never takes a lost one's.
- Saved: `climbed` on a row of the player's body list, written only when true. A save from before reads as it did; numbers used up before this stay used.
- The action bar's "dust left in the other body" line reads that body by the same row, as the newest row is no longer always the one left.
- Tests: `LinkStateTest` (three bodies through two climbs and a save, a lost body's number, the body left found by the one entered), `ClimbGameTests.aClimbOutAndBackKeepsEachBodysOwnToTheUnit` (two parked bodies: 1 and 2 before, after and back).
- Seen to fail: four unit faults and one game fault (tools/fault.py): the pickers numbering the bodies by their place on the list.
- Not seen in a client: only the number in the picker's rows differs.
- Known issues: `climb-in` is half fixed. The player file still grows by a short row a climb, as that row is what tells an old copy left by a crash.

## Decisions pending (for the owner)
- (n1222z-q-climb-number) The body you leave takes the number of the one you climb into, so with three bodies a number belongs to the place on the list, not to one body for good. Recommended: keep it.

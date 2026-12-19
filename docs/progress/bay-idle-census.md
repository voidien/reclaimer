## Ships: bay-idle-census, a Repair Bay holding a vessel with nothing done counts it every 10 seconds, not every second (2026-12-19, bay-idle-census)

A fix of the known issue `bay-work-idle-census` (crash plan PR 8's review): a bay holding a vessel with nothing to do counted what was left (a walk of every block of the vessel, and its ghosts read twice) every second for as long as it held, on a 256-side vessel a walk of the whole plot each second.

- `station/BayWork.IDLE_LOOK` (200 ticks): while nothing was done this hold, the look at whether the work is done comes every 10 seconds; such a look can't find it done (a vessel that came in whole stays held), it only says working or idle. New work is still found by the look for work every half second, and once the bay has done some, the done look is every second again.
- `RepairBayBlockEntity.doneLooks()`: how often this hold the bay counted, for tests and readouts.
- No saved data, packet, event or config change.

Tests: GameTest `BayWorkGameTests.anIdleHoldIsCountedRarelyAndStillFindsNewWork` (a whole deck held 150 ticks is counted once; a plating broken off it then is put back and the bay is done).
Faults: 1 in `~/Projects/reclaimer-audit/solo-1218/bay-idle-census/faults.txt` (the look every second again), caught.
Not seen in a client: no text or picture changes.

## Decisions pending (for the owner)

- (n1219a-da-bay-idle-look) While a held vessel has had nothing done this hold, the bay's working/idle label and its `left` count refresh every 10 seconds rather than every second, so an idle hold no longer walks the vessel every second; new work is still found within half a second. Decided alone (an implementation detail), on the Running page.

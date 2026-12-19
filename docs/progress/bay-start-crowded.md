## Ships: bay-start-crowded, the Repair Bay's start() looks inside before it takes the let-go mark off (2026-12-19, bay-start-crowded)

A fix of the known issue `bay-cc-start-crowded-unmarks` (crash plan PR 10's review). `start()` took the let-go mark off the one vessel it saw inside at the bay's last tick, then looked again: a second vessel come in since made it crowded, but the first was unmarked already and was held as soon as the other left, though its computer had been told the bay was crowded.

- `station/RepairBayBlockEntity.start`: looks inside afresh first (`judgeHold`, with the mark still on, so it takes nothing), then takes the mark off only when the one vessel inside is still the only one. No saved data, packet, event or Lua change: `start()` answers as documented.

Tests: GameTest `BayCCGameTests.startWithASecondVesselInKeepsTheFirstLetGo` (a deck let go by `stop()`, a second deck moved into the box, `start()` answers crowded, and once the second deck is gone the first is still let go and not held). The race itself (a vessel in since the bay's last look) could not be staged: Sable moves a teleported deck before the bay's next look, in a GameTest the bay has always seen it when `start()` runs.
Faults: 1 in `~/Projects/reclaimer-audit/solo-1218/bay-start-crowded/faults.txt` (the fresh look's count ignored: crowded passes as one), caught.
Not seen in a client: no text or picture changes.

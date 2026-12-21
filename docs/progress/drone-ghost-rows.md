## 2026-12-21: A drone that is gone leaves the drone index (`drone-ghost-rows`)

- Fixes the known issue `drone-index-2`: a drone picked up, its chunk unloaded and saved without it, then a crash before the next autosave, left a row in the saved drone index with no drone behind it. Since `station-drones` such a row could also take one of a Station Core's nine loaded chunks for good, and it stayed on the Control Panel's lists.
- `DroneIndex` looks every 100 ticks. A row goes when two looks in a row find its chunk loaded with its entities and no drone of that id in any level. It stays while a player flies the drone or has it in an outbox (`DroneRows.holds`), and while its owner is away. If a row ever went wrongly, the drone writes it again as it arrives.
- Tests: `DroneIndexGameTests.aGhostRowLeavesTheIndexAndNoOtherDoes` (the ghost goes; a drone that is there, one in a chunk that is not loaded and one whose owner is away stay) and `aFlownDroneKeepsItsRowWhileItIsFlown`. The first watches the live drone's row on every tick: a drone writes a missing row again within a second, so one look missed a loss. Faults 5 of 5 caught.
- Not seen in a client: server only.

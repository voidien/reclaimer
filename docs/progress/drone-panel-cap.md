## 2026-11-17: drone takeover PR 4b, the body panel shows a flown drone's top speed and its one slot
The body panel's flight line read the body's own top speed from its parts, so a flown drone's body showed 10 b/s, while it flies no faster than the drone itself, `helper.speed` (0.35 blocks a tick, 7 b/s; PR 3's cap in `Handling.of`).
- `flight/Handling.unburned(player)`: the body's own handling with no burn, a flown drone's body still capped at the drone's speed as in `Handling.of`. `client/screen/BodyPanel` draws its flight line from it, so the line doesn't jump during an Afterburner burn either (it never did: the panel read the parts).
- Its inventory line read the parts' slot count too ("Inventory 18/36"), while a flown drone's body opens only slot 0 (PR 3). `body/InventoryLock.openSlots(player)`: 1 for a drone body, the parts' count for any other; the panel's line reads it.
- GameTest `DroneTakeoverGameTests` (the slot and cap test) also checks `Handling.unburned` and `InventoryLock.openSlots`: the drone's speed and one slot while flown, the main body's own after the wake.
- `docs/design/plans.md`: PR 4b done; 4a, the picker's drone rows (an icon, the battery), is left.
- Checks: 3 of 3 `DroneTakeover` GameTests. Faults, 2 of 2 caught (`tools/fault.py`): `Handling.unburned` without the cap; `InventoryLock.openSlots` giving the parts' count for a drone body.
- Seen in a client (`tools/client-test/quick.sh`, `scene drones`, `link force` into a drone, the Replicator's Body tab): "Accel 0.032 · 7.0 b/s" and "Inventory 1/36" for the drone body; before, 10.0 b/s and 18/36.
- Not seen in a client: the main body's lines after a wake, which read as before (the GameTest checks them).

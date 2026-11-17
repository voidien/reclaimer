## 2026-11-17: a drone body opens one inventory slot (drone takeover PR 3, second part, `drone-one-slot`)
The second of drone takeover PR 3's limits (`docs/design/plans.md`, "Next, drone takeover"; the owner's `ar1116-drone-body`: the drone's one cargo stack). The speed cap is PR 3's last part.

- **What it does.** While the body worn is a flown drone's, `InventoryLock.isLocked` opens main-inventory slot 0 alone (`InventoryLock.DRONE_SLOTS`), where the drone's stack goes; the other eight hotbar slots lock with the three rows. It reads `BodyRules.droneBody` from the body attachment, which is synced, so the client's slots lock alike and all three lock mixins and every caller follow. As for any lock, a locked slot can still be emptied, so nothing is trapped, and a creative or spectator player is not limited. Nothing changes for any other body: the old rule (the hotbar always, then `BodyStats.inventorySlots()`) is the same expression.
- **Tests.** `DroneTakeoverGameTests.aDroneFlownAndLeftIsADroneAgainWithWhatItsBodyHeld` checks slot 0 open and slots 1, 8 and 35 locked, that a block of dirt picked up is refused, and that 2 cobblestone join the drone's 5 in slot 0.
- **Fault checks, 1 of 1 caught.** Without the drone rule slots 1 and 8 were open and the dirt was taken. The filtered run `DroneTakeover,HelperDrone,Body` passed 199 of 199, `BodyGameTests`' lock boundary included.

Not seen in a client: the lock is the one the inventory screen already draws; a client look comes with PR 4's drone HUD.

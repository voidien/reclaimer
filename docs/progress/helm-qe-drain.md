## Fix: rolling at the Helm dropped the held item or opened the inventory
- **Found** going over the repository (the owner's ask of 2026-11-06). Q and E roll at the Helm, and are also vanilla's drop and inventory keys, so rolling dropped what the pilot held or opened the inventory. The owner's answer of 2026-11-06: Q/E keep rolling; drain the vanilla clicks while piloting.
- **Fix:** `ClientPilotController.onClientTick` (`ClientTickEvent.Pre`, before vanilla reads its keys): while piloting with no screen open, the clicks of `keyDrop` and `keyInventory` are drained when they share a key with a roll key. A player who moved roll elsewhere keeps Q and E as they were.
- **Client check:** not run. Landed without one on the owner's word of 2026-11-06 ("land everything").

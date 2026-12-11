## Fix: the Inventory tab in creative opens vanilla's creative inventory (2026-12-11, creative-inventory-tab)

- Known issue `ai-tabs-creative-inventory-tab` (2026-12-03), as the owner answered row `n1203s-creative-inventory-tab` ("Open vanilla's creative inventory, as the keys do"): the Replicator's and the Control screen's Inventory tab sent `OpenInventoryPayload`, which the server turns away for a creative or spectator player, so the click did nothing there. Both tabs now call `ClientInventoryController.open`, as the I and E keys do: in survival and adventure its `InventoryScreen` is cancelled and the payload sent as before (the body inventory), in creative vanilla's inventory opens its creative screen, and on a horse or a boat with a chest that mount's inventory opens, as the keys do.
- Tests: none new (client glue: the tabs now take the keys' one route, `ClientInventoryController.open`, which no unit test can reach).
- Client look: in creative at GUI 2 (640 x 360), R opened the Replicator and a click on its Inventory tab (`quick.sh gclick`) opened `CreativeModeInventoryScreen` (`quick.sh gui`); before, the click did nothing. K, which opens the terminal's last tab, Inventory, opened the same screen.
- Known issues: the known issue's file is deleted.

## Decisions pending (for the owner)
- None.

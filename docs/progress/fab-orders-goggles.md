## 2026-11-16: Fabricator orders from the screen, PR 4: the goggles line
Last of the orders screen's plan steps (PR 1 the server side, PR 2 the Keep panel, PR 3 the Orders tab). The Fabricator's goggles (and Jade, which reads the same lines) now say "Standing orders: 3" when it holds any, between its queue and what waits to be taken.

- **Counted on the server, and sent as a count:** the update tag the client gets carries `orders_held` (a number, only when the block holds an order, never saved) and none of the orders, as it carries `unread_held` for what is kept for a missing mod. A client that is sent none shows no line, so a Fabricator that has had its orders taken away stops saying so at the next update (the goggles' own check, every 20 ticks, sends it when the line changes).
- **Test:** `FabricatorOrdersScreenGameTests.theGogglesSayHowManyOrdersAFabricatorHolds` (no line with no orders and no count sent; the server's line; a client loaded from the update tag holds no orders and says the count; the count is not saved; a client forgets it when the orders go).

## Decisions pending (for the owner)
- **The line says how many orders, not how they stand.** Default: "Standing orders: 3". The other way: "Standing orders: 3 (1 short)", which needs the server to work out how each stands (a dry run of each short order) for every Fabricator a player looks at, not only for one with a screen open. The screen's Orders tab already shows how each stands.

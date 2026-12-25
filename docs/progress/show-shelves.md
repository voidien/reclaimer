## 2026-12-25: a Wall Shelf and Tool Hooks show what you put on them (`show-shelves`)
The owner's pick of 2026-12-25: wall shelves that show items and tool racks, hands only, as the Table.
- **Wall Shelf** (`wall_shelf`): two boards, six places. **Tool Hooks** (`tool_hooks`): four hooks. Use an item on a place and one of it is there for all to see; an empty hand takes it back.
- Both hang on a wall. Clicked on a floor they face the player.
- Hands only: no hopper or funnel reaches them. A computer reads what is on each place.
- What they hold goes with them aboard a ship or a station and back, once. Broken, they drop it; a thing of a mod that is gone is kept as saved and goes with the block's own item.
- The Parts Shelf and the Tool Rack, kept by the owner as looks, are unchanged.
- Art: two models from the model kit (`tools/art/models/specs/block/wall_shelf.js`, `tool_hooks.js`).
- Tests: `ShelfLayoutTest`, `ShelfGameTests` (2), `RemovalPathsGameTests.aWallShelfKeepsEveryItemOnceThroughEveryRemoval`, `KeptItemsGameTests.aWallShelfItemCarriesWhatItCantReadAndSetDownKeepsIt`, `CCPeripheralGameTests.theShelfIsAPeripheral`, a holder in `StationGameTests`.
- Client look: 2026-12-25, a shelf with six things and hooks with four tools on a wall, and both on all four sides of a pillar.

## Decisions pending (for the owner)
- (n1225q-shelf-names) **Their names:** Wall Shelf and Tool Hooks (taken), beside the Parts Shelf and Tool Rack that are looks only / the two looks go, and these take their names.
- (n1225q-shelf-one) **How much goes on a place?** One item (taken, as the Table) / a whole stack.
- (n1225q-shelf-price) **Price:** four from one hull plate and 3 / 1 dust for the shelf, 4 dust for the hooks, at First Structure; by hand from plates with copper sheets or an iron ingot (taken, as the pieces beside them).

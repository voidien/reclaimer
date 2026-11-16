## 2026-11-16: CC track, item 3: the Salvage Turtle
The last of item 3's turtle upgrades (the Drilling and Prospecting Turtles and the Dust Collecting Turtle are done): a turtle that carries the **Salvage Tool** takes apart what a body's Salvage Tool takes apart. The owner had not ruled on it; the design below is mine.

- **A tool, used by `turtle.dig()`** (`digUp()`, `digDown()`), type `void_reclaimer:salvage_tool` in CC's registry of turtle upgrade types, the datapack entry `computercraft/turtle_upgrade/salvage_tool.json` on the existing Salvage Tool module (`compat/cc/SalvageTurtleUpgrade`). It handles the dig itself, rather than wrapping CC's tool as the Drilling Turtle does, because the refund is dust and the block must give no drop: CC's tool would bring the block's own item into the turtle's inventory, a free refund of the whole.
- **What it takes apart:** a block of `#void_reclaimer:salvageable`, with no drop. A block that is not salvageable fails with `Nothing to salvage here`, so a pickaxe on the other side still digs. A claim's veto of a player's break (`BlockEvent.BreakEvent` for a fake player) stops it, with CC's own `Unbreakable block detected`.
- **The dust goes into a Dust Tank touching the turtle,** on any side but the one it digs: the first with room for the whole refund, in the order down, up, north, south, west, east (`DustSources.BLOCK`, `give`, all or nothing). The refund is the player's: the data map's value, else the share `salvageRefund` of the cheapest Replicator recipe (`Salvage.refundOf`, taken out of `Salvage.onBreak` so both use one rule). A turtle has no dust of its own. A block with nothing to refund needs no tank; with a refund and no tank with room the dig is refused and changes nothing.
- **Whole items:** a Data Core is cut out of its wreck whole (`SalvagedWhole`) into the turtle's inventory, and into the world beside it when that is full. As for a player, the rest of what a block held is lost with it.
- **Fuel:** the config `salvageTurtleFuel` (1) a dig, none for a turtle that needs no fuel; a short turtle gets `Out of fuel`; a failed dig costs nothing.
- **Tests:** `CCSalvageTurtleGameTests`, a real CC turtle: not salvageable, no fuel, no tank, the dig and its refund in the tank and its fuel, a full tank; and a Data Core.

## Decisions pending (for the owner)
Defaults taken alone while the owner is away (each is on the Running Decisions page):
- **The dust goes into a Dust Tank touching the turtle, and a dig with a refund and no tank is refused.** Other ways: the refund is lost when there is no tank (the dig goes ahead); or it goes into a Dust Tank item in the turtle's inventory.
- **The refund is the player's rule** (half the Replicator cost). Other way: a turtle gets less, or more, as it has no body to wear.
- **One fuel a dig,** as the drill. Other way: dearer, since a dig returns dust.
- **A Data Core comes out whole,** as it does for a body. Other way: a turtle breaks it like anything else and leaves a shard.

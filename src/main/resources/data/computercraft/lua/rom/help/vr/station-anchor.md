# Station Anchor

What a player can do at the anchor by hand.

- `getName()`: the station's name
- `setName(name)`: renames the station (empty restores the default; cut at 32 characters; an addon may refuse it, `BlockRenameEvent`)
- `isAssembled()`: whether the anchor is built into an assembled station (a Sable ship)
- `assemble()`: assembles the connected blocks into a station, as at a Station Core: `assembled`, `already_assembled`, `nothing`, `too_big` or `failed`
- `disassemble()`: sets the station down as blocks, as at a Station Core: `disassembled`, `not_assembled`, `not_level`, `blocked`, `docked`, `outside_world`, `nothing` or `failed`
- `getMaxBlocks()`: the most blocks it assembles into one station (`station.anchorMaxBlocks`, 2,000)
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in its reserve, and the most it holds (`station.anchorFeBuffer`)
- `getEnergyUse()`: Forge Energy it uses each tick it holds its station as it is now; a stop costs more, by the energy of the motion
- `getHoldCost()`: Forge Energy a tick holding its station has cost beyond `getEnergyUse()` over the last second: the stops its Anchors paid for (a hit, a black hole's pull, a steady push), exact, with its fraction (the Anchor's screen and goggles round it up); 0 while nothing pushes it or it holds no station
- `getTimeLeft()`: whole seconds its reserve lasts at its upkeep and what holding has cost of late, as its low-reserve warning counts them; -1 while nothing drains it
- `getHold()`, `setHold(hold)`: its switch: `true` holds the station still while there is charge, `false` lets it drift
- `isHolding()`: whether it holds its station still right now: assembled, switched to hold and with charge
- `getChestSize()`: how many slots of its chest are open now (`station.anchorChestSlots`, one more for each `station.anchorChestBlocksPerSlot` blocks of station, up to `station.anchorChestMaxSlots`)
- `getBuilder()`: the name of the player who built the station (placed its heart; a player not online shows by the name the server last saw, or by id), or `nil` when it has no builder (a machine placed it, and every player sees its marker)
- `sharedWith()`: the names of the players its builder shared its HUD marker with, in the order they were added; any computer may read it (a player not online shows by the name the server last saw, or by id)
- `share(name)`: shows the station's HUD marker to the player called `name` (case ignored) too, as its builder can at its screen; `false` when they already see it (on the list, or its builder). Errors for a station with no builder (every player sees its marker) or a player not online now (a name is never looked up beyond the players online). Only the marker: the station's perks, screens and drone charging are the same for every player. Only a computer the station's builder or an operator placed may call it (see "Who placed a computer", after the Station Anchor); any other gets the error "Only a computer the station's builder or an operator placed can change who sees its marker"
- `unshare(name)`: takes the player called `name` off the list, online or not; `false` when they were not on it, an error when no player online or on the list has that name; only from a computer the station's builder or an operator placed, as `share`
- `preview()`: what sneak-use would do now, changing nothing, as at a Station Core
- `getPosition()`: `{ x, y, z }` where the anchor is in the world right now

## Who placed a computer
`share` and `unshare` on a Station Core or Station Anchor work only from a computer its builder placed, or one an operator placed. `sharedWith()` and `getBuilder()` work from any computer. Who counts as a computer's placer:

- a Computer or Advanced Computer (or a Command Computer): the player who placed its block by hand. A machine (a Deployer, any fake player) placing it records nobody. A computer placed before this rule came in counts as nobody until it is broken and placed again.
- a Turtle: whoever CC: Tweaked itself recorded as placing it, but only when that player placed it by hand. A turtle a machine placed (a Deployer, another turtle, any fake player) is nobody's, even though CC records the machine's player as its owner, until a player places it by hand again. Moving keeps it as it was.
- a Pocket Computer: the player holding it.
- several running computers with one id (a copy): someone only when all of them have the same placer.

Only station sharing and the `display` API (below) ask who placed a computer; every other peripheral works from any computer (`n1214e-q-cc-placer-wider`, later).

CC: Tweaked's own inventory methods work on the anchor too (`size()`, `getItemDetail()`, `pushItems()`, `pullItems()`). A real computer lists the types `void_reclaimer:station_anchor`, then `inventory`, `energy_storage` and `void_reclaimer:control_settings` (its Hold setting, "Block settings") in no set order, and `list()` is CC's own (the anchor has none of its own, as the Core has none): it gives `{ name, count }` per slot, empty slots left out, and `size()` is every slot the chest can ever have, 128 (`CCRealComputerGameTests`, `docs/progress/anchor-list-gt.md`), most of them closed on a small station: a script that fills slot by slot should stop at `getChestSize()`, since a closed slot takes nothing. CC's `list()` does give what a closed slot still holds from when the station was bigger, in the slot it sits in.

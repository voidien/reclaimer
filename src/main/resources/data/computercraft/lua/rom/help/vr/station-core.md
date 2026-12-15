# Station Core

What a player can do at the core by hand.

- `getName()`: the station's name
- `setName(name)`: renames the station (empty restores the default; cut at 32 characters; an addon may refuse it, `BlockRenameEvent`)
- `isAssembled()`: whether the core is built into an assembled station (a Sable ship)
- `assemble()`: assembles the connected blocks into a station: `assembled`, `already_assembled`, `nothing`, `too_big` or `failed`
- `disassemble()`: sets the station down as blocks: `disassembled`, `not_assembled`, `not_level`, `blocked`, `docked` (a clamp holds a ship), `outside_world`, `nothing` or `failed`
- `getPosition()`: `{ x, y, z }` where the core is in the world right now
- `getFilledSlots()`: how many of the station chest's slots hold something
- `getChestSize()`: how many slots of the station's chest are open now (`station.coreChestSlots`, one more for each `station.coreChestBlocksPerSlot` blocks of station, up to `station.coreChestMaxSlots`)
- `getBuilder()`: the name of the player who built the station (placed its heart; a player not online shows by the name the server last saw, or by id), or `nil` when it has no builder (a machine placed it, and every player sees its marker)
- `sharedWith()`: the names of the players its builder shared its HUD marker with, in the order they were added; any computer may read it (a player not online shows by the name the server last saw, or by id)
- `share(name)`: shows the station's HUD marker to the player called `name` (case ignored) too, as its builder can at its screen; `false` when they already see it (on the list, or its builder). Errors for a station with no builder (every player sees its marker) or a player not online now (a name is never looked up beyond the players online). Only the marker: the station's perks, screens and drone charging are the same for every player. Only a computer the station's builder or an operator placed may call it (see "Who placed a computer", after the Station Anchor); any other gets the error "Only a computer the station's builder or an operator placed can change who sees its marker"
- `unshare(name)`: takes the player called `name` off the list, online or not; `false` when they were not on it, an error when no player online or on the list has that name; only from a computer the station's builder or an operator placed, as `share`

CC: Tweaked's own inventory methods work on the core too (`size()`, `getItemDetail()`, `pushItems()`, `pullItems()`). `list()` is CC's own and gives what the chest holds, slot number to `{ name, count }`, empty slots left out (the Core has no `list` of its own: it was never reached, `t1118a-core-own-list-shadowed`), and `size()` is every slot the chest can ever have, 512 (`CCRealComputerGameTests`, `docs/progress/core-list-gt.md`), most of them closed on a small station: a script that fills slot by slot should stop at `getChestSize()`, since a closed slot takes nothing.
- `preview()`: what sneak-use would do now, changing nothing: `{ action, blocks, limit, problem, count }`; `action` is `assemble` or `set_down`, `problem` is `none` or what `assemble()`/`disassemble()` would return, `count` the blocks that are the problem (or the degrees off level for `not_level`)
- `getDronesCharging()`: how many Helper Drones are close enough to charge from this core

## Blueprints: the Blueprint Printer (2026-11-15, build-order step 6, PR 4)
- **`blueprint/BlueprintPrinterBlock` and `BlueprintPrinterBlockEntity`:** a block that prints a deployed schematic (a blueprint, or any other Create schematic) by itself, from the storage beside it. Using a deployed schematic on it loads it, and the one it held comes back to the hand. Sneaking with an empty hand takes it out, and an empty hand shows its state. It has no screen. Every `blueprint.printerTicks` (4) ticks it prints at most one cell. The cells come lowest first, as the Swarm takes them (`SchematicPrint.left`, now public), from those within `blueprint.printerRange` (32 blocks) of the printer. Each cell is paid as the Schematicannon pays (`ItemRequirement.of`: the block's item, or durability for a tool), from the storage linked around it. That is the Fabricator's rule (`fabricator.StorageLinks.around`, read up to `fabricator.storageSlots` slots). Each cell also costs `blueprint.printerFePerBlock` (500 FE) from its own buffer of `blueprint.printerFeBuffer` (20,000 FE), which takes FE on any face. It reads the plan in passes: a pass walks the cells left in reach, 64 of them each interval. A pass that prints nothing names the first item missing, or says every cell is blocked, and looks again 2 s later. A redstone signal or a computer pauses it. It prints in open space only: a printer or a schematic in a ship's plot says so and prints nothing. Before each cell it posts `BlueprintPrintEvent`, then NeoForge's place event. Either can stop the cell, and then nothing is paid. A schematic saved by a mod that is gone is kept as saved, and the printer takes no other while it holds one. A break drops the schematic.
- **`api/event/BlueprintPrintEvent`** (cancellable): one cell of a blueprint is about to be printed. It carries the level, the cell, the state and the printer's position, or the player for the Swarm (`SchematicPrint` posts it too).
- **Status (a fixed set):** empty, unreadable, not deployed, no file, on a vessel, paused, no power, missing, blocked, far, printing, done. Goggles, Jade (`display_readable`) and the CC peripheral read it.
- **CC:** `compat/cc/BlueprintPrinterPeripheral` (`getStatus`, `getEnergy`, `getEnergyCapacity`, `getEnergyUse`, `getRange`, `getMissing`, `getLeft`, `getPrinted`, `isPaused`, `setPaused`), in `docs/CC_PERIPHERALS.md`.
- **Unlock:** a Replicator recipe at Starship, under Blocks: 50 Metallic, 40 Silicate, 20 Ice and 60 Carbon dust (or less with the items), plus a motor and two circuits. Placeholder price.
- **Tests:**
  - `BlueprintPrinterGameTests.thePrinterPrintsABlueprintFromTheStorageBesideIt` (main suite, X 543,000): a 5 x 5 iron deck with a chest on it is saved from a ship and deployed beside the printer. A chest below the printer holds 20 iron blocks and a chest. The checks, in order:
    - paper is refused;
    - with no FE: no power;
    - with a 1-block range: far;
    - with the chest's cell refused through the event: 20 cells printed, the chest cell left air, the supply paid, 20 blocks' FE spent, and missing iron;
    - with 5 more iron and the refusal lifted: all 26 cells, the printed chest empty, the supply empty, 26 blocks' FE, 26 printed, and done.
  - `CCPeripheralGameTests.theBlueprintPrinterIsAPeripheral`.
  - `StationGameTests` HOLDERS keeps a printer's schematic aboard a station.
  - `StorageCapabilityGameTests` lists the printer's slot as kept inside on purpose.
- **Seen to fail** (`tools/fault.py`, one cold run of four, all caught):
  - with the payment left out, it printed 25 cells with 20 iron;
  - with the FE left unspent, 20 blocks cost 0 FE;
  - with the range filter left out, it read printing with every cell out of range;
  - with the event's post left out, it printed the refused chest cell (21 cells with 20 iron).

## Known issues
- **A player can't load the printer by hand yet.** Create's client takes a right-click with a schematic in the main hand on any block but its own Schematicannon and Deployer (`SchematicHandler.onMouseInput`), and cancels it, so the click never reaches the printer. The next PR (4b) lets it through for the blocks of a new tag, `void_reclaimer:takes_schematics`. Until then only a test can load it.
- **It pays only while the Fabricator's storage links are on.** It uses the Fabricator's `fabricator.storageLinks` setting: with that off, the printer has no storage to pay from.
- **Cells in chunks that are not loaded are not counted,** so a schematic that reaches into one can read done while those cells are still empty.
- **Power is checked first:** a printer with no FE reads "no power", even when its schematic is done.
- Printing onto a ship's plot comes later (the owner's answers of 2026-11-15).

## Placeholder textures
- `block/blueprint_printer_side.png` and `block/blueprint_printer_top.png`: the Fabricator's faces recoloured blue (in `tools/art/asset_list.py`).

## Decisions pending (for the owner)
- **What opens the printer, and its price** (`n1115b-printer-unlock`): default, a Replicator recipe at Starship (where ships begin), with a placeholder price of 50/40/20/60 dust, a motor and two circuits.
- **Its numbers** (`n1115b-printer-numbers`): default, 500 FE a block, a 20,000 FE buffer, a 32-block reach and one block every 4 ticks (5 a second), all in the config's `blueprint` section.
- **Its controls** (`n1115b-printer-controls`): default, no screen. A deployed schematic used on it loads it, and sneaking with an empty hand takes it out. A redstone signal or a computer pauses it. Its slot is no item capability, so hoppers and funnels can't load it, and a hopper below can't pull the schematic out mid-print. It is the first entry in `StorageCapabilityGameTests.KEPT_INSIDE`.

## Ideas for the owner
- Give the printer an insert-only item capability that takes only deployed schematics, so a computer (`pullItems`) or a funnel could swap blueprints for a print queue, while nothing could pull one out.
- Show the blueprint to the client (the plan's cells sent once, drawn as an outline like a ghost's), so a player sees what the printer or the Swarm has left without holding the Schematic. This is the Swarm PR's idea too.

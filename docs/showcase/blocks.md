# Showcase: Blocks

The exhibits of this wing ([README](README.md)). `ExhibitsListedTest` fails if an exhibit has no row here.

| Slot | Id | Span | Shows | Supplies |
|---|---|---|---|---|
| 0 | `blocks_hull` | 1 | Every hull plate grade and paint as block, slab and stairs; viewport, viewport pane (two joined), deck grating and its slab, hull frame on all three axes, hull truss, hull door (placed as a player would), hull hatch, a sliding hatch and an iris hatch of four, hull lamp, light strip | Creative energy, levers, redstone |
| 1 | `blocks_asteroid` | 1 | The four base rocks, the four rich rocks, every asteroid stone, ice and snow | A Mechanical Drill |
| 2 | `blocks_ores` | 1 | Every asteroid ore | An Ore Prospector |
| 3 | `blocks_machines` | 1 | Every other block with a block entity, alone and idle; Station Core and Relay in glow item frames, since placing one registers it | none |
| 4 | `blocks_earth` | 1 | Ashen slag, portal frame, airship envelope, gondola hull, airship propeller, bio engine, Terraforming Spire, Monolith and Pylon stone; Data Monolith and Shield Pylon in glow item frames | none |
| 5 | `blocks_relic` | 1 | The relic blocks (the relic core has no item and is left out) | A Cutting Torch, a Salvage Tool |
| 6 | `blocks_other` | 1 | The catch-all: scaffold, tether anchor, the old kinetic drive base, payload chamber and magnetic barrel nozzle, and any block no rule names | none |
| 7 | `items_archive` | 1 | Chests with one of every item of ours, creative tab order first; a holo per chest names its first and last item | none |
| 8 | `fluids` | 1 | A filled Create fluid tank per fluid of ours, its name on a holo | none |

## How the hall sorts blocks
`blocks/BlockCategories.of(path)` puts each block of `ModBlocks.BLOCKS` in a gallery by its id; one no rule names goes to `blocks_other`, so a new block always shows somewhere. A block without an item (the Helm's top, a Spire's column, a launch pad, the portal, a probe in flight, a wreck's relic core) is left out. Each gallery lays its blocks on pale plates every 3 blocks in rows of 12, a Holo Projector behind every three naming them left to right as a visitor at the front sees them (east first: they look south), and grows a row deeper as it gains blocks. A block that changes the world when placed (`BlockCategories.framed`: Data Monolith, Shield Pylon, Station Core, Relay) hangs in a glow item frame instead. A new block of that kind belongs in that list.

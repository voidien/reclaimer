# Showcase: Deep space

The exhibits of this wing ([README](README.md)). `ExhibitsListedTest` fails if an exhibit has no row here.

| Slot | Id | Span | Shows | Supplies |
|---|---|---|---|---|
| 0 | `asteroids` | 2 | A small rock of each dust kind and a large metallic one cut open, written block by block as the generator writes them, veins and rich rock included | Mechanical Drill, Matter Harvester, Ore Prospector, Mining Laser |
| 2 | `dust_cloud` | 1 | A lamp at the middle of the nearest dust cloud (it stands where the world put the cloud, within 4,000 blocks of its slot, or at its slot if none), and a screen with the cloud's kind, radius and density | Dust Sensor, Cloud Collector |
| 3 | `relic_ark` | 1 | The `ark` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 4 | `relic_cargo_section` | 1 | The `cargo_section` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 5 | `relic_comms_buoy` | 1 | The `comms_buoy` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables and log shards (no core) | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 6 | `relic_crashed_skiff` | 1 | The `crashed_skiff` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables and log shards (no core) (an Earth crash design, shown whole in space) | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 7 | `relic_crashed_transport` | 1 | The `crashed_transport` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core (an Earth crash design, shown whole in space) | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 8 | `relic_escape_pod` | 1 | The `escape_pod` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables and log shards (no core) | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 9 | `relic_great_ark` | 3 | The `great_ark` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 12 | `relic_great_mind` | 3 | The `great_mind` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 15 | `relic_hulk` | 1 | The `hulk` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 16 | `relic_lattice` | 1 | The `lattice` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 17 | `relic_node` | 1 | The `node` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 18 | `relic_overseer` | 2 | The `overseer` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 20 | `relic_probe` | 1 | The `probe` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables and log shards (no core) | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 21 | `relic_skiff` | 1 | The `skiff` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables and log shards (no core) | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 22 | `relic_transport` | 1 | The `transport` wreck from a fixed seed, by `Relics.build` and `Relics.write`: its lockers with their loot tables, its prize, its core | Relic Scanner, Wreck Finder, Salvage Tool, Cutting Torch |
| 23 | `dyson` | 2 | The launch complex as the `launch` scene builds it, but idle: Launch Controller, Scaffold ring, assembled pad, creative motor at 0 RPM | 16 satellite payloads, 16 truss modules |
| 25 | `weather` | 1 | A screen for each kind of weather in this world: where and when it comes, what shelters you, what it does, its id for `weather start` | Storm Scanner, Deflector |
| 26 | `test_starship` | 1 | The test starship, drifting round its spot | a Test Starship |

Wrecks are written a chunk a tick, as the world writes them, from a seed fixed for each design, so a rebuild is the same wreck. Each design of today has its slot; a design a datapack adds has none. Wreck sizes in `RelicExhibit.DESIGNS` are what each seed builds, and the exhibit's check fails if a wreck outgrows its room or its label's locker count.

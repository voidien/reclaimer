# Ponder catalog

Every Ponder scene, every rig that could become one, and every machine that has neither. Hold W over an item in the game to play a scene. `PonderCatalogTest` fails when a scene, a structure or a block entity is missing from this file, so add yours in the same PR.

Structures are written by `tools/ponder_structures.py` to `assets/void_reclaimer/ponder/`. How to add a scene is in `docs/design/machines-and-materials.md`, "Ponder scenes".

## Scenes
| Item | Structure | Title |
|---|---|---|
| Electrolyzer | `electrolyzer` | Splitting Water with the Electrolyzer |
| Spinner | `spinner` | Spinning Graphite into Carbon Thread |
| Cloud Siphon | `cloud_siphon` | Condensing a Dust Cloud |
| Chemical Thruster | `chemical_thruster` | Pushing a Vessel with a Chemical Thruster |
| Heater | `heater` | Heating a Basin with the Heater |
| Quantum Receiver | `quantum_receiver` | Drawing Power from the Dyson Sphere |
| Probe Launcher | `probe_launcher` | Firing a Probe Launcher |
| Relay | `relay` | Carrying a Signal with Relays |
| Charging Pad | `charging_pad` | Charging Helper Drones |
| Helper Drone (the item) | `helper_drone` | Ferrying Items with a Helper Drone |
| Backup Core | `backup_core` | Coming Back with a Backup Core |
| Uplink Seat | `uplink_seat` | Running a Remote Shell from an Uplink Seat |
| Cargo Railgun, and the Railgun Catcher (`railgun_catcher`) | `cargo_railgun` | Sending Cargo by Railgun |
| Ion Thruster (`ion_thruster`), RCS Thruster (`rcs_thruster`) and Gyroscope (`gyroscope`) | `ship_parts` | Flying a Vessel on Forge Energy |
| Bio Engine | `bio_engine` | Flying on Earth with a Bio Engine |
| Holo Projector | `holo_projector` | Showing Words with a Holo Projector |
| Terraforming Spire | `terraforming_spire` | Healing Earth with a Terraforming Spire |
| Launch Controller | `launch_controller` | Launching to the Dyson Sphere |
| Data Monolith | `data_monolith` | Raising a Data Monolith |
| Helm | `helm` | Flying a Vessel from the Helm |
| Shield Pylon | `shield_pylon` | Charging a Shield Pylon |
| Five Sequenced Assembly parts (see Rigs) | `assembly` | Making Parts by Sequenced Assembly |
| Zero-G Precision Frame | `assembly_line` | Making a Part in One Pass (the showcase's one-pass line for its recipe, which `factory_run_assembly` runs; not a rig) |
| Carbon Paste, Silicon-Carbide Slurry, Doped Silicon Ingot | `heater` | Mixing Parts in a Basin |
| Station Core (`station_core`) and Docking Clamp (`docking_clamp`) | `station` | Building a Station and Docking at It |
| Blueprint Printer | `blueprint_printer` | Printing a Blueprint |

## Rigs
A rig is a structure a GameTest runs for real, in deep space with a real motor (`gametest/Rigs`), so a scene built on it shows something a test has proved.

| Rig | Runs | Test | Scene |
|---|---|---|---|
| `press` | Every pressing recipe, on a Mechanical Press over a Depot | `PressRigGameTests` | None yet |
| `assembly` | Every Sequenced Assembly recipe, on a belt under a Deployer, a Press and a Spout | `AssemblyRigGameTests` | `assembly`, for the five parts it makes: Zero-G Precision Frame, Atmospheric Catalyst Core, Shell Truss Module, Swarm Satellite Payload, High-Output Solar Sail |
| `deployer` | Every deploying recipe, on a Deployer over a Depot | `DeployerRigGameTests` | None yet |
| `fan` | Every fan recipe, on an Encased Fan blowing through water, lava or powder snow onto a Depot | `FanRigGameTests` | None yet |
| `mixer` | Every unheated mixing recipe | `BasinRigGameTests` | None yet |
| `mixer_heated` | Every heated and superheated mixing recipe, on a Blaze Burner | `BasinRigGameTests` | None yet |
| `compactor` | Every compacting recipe, on a Press over a Basin | `BasinRigGameTests` | None yet |
| `millstone` | Every milling recipe | `GrindRigGameTests` | None yet |
| `crusher` | Every crushing recipe, on two wheels feeding a Depot | `GrindRigGameTests` | None yet |

## Machines with no scene
Blocks with a block entity. The first group would teach most, because how they work can't be guessed from the block.

| Block | Why a scene would help |
|---|---|
| `launch_controller` | The 15 x 15 ring, sneak-use to assemble, the 64 RPM minimum |
| `station_anchor` | Building a first platform round it and sneak-use to assemble, as at a Station Core; a scene once it holds its station still on its charge |
| `data_monolith` | The ghost, printing it, power and the slots |
| `terraforming_spire` | The tower's shape and what a pulse burns |
| `airship_propeller` | Rotation and thin air |
| `fabricator` | Queuing from what the body carries, the output and pipes; worth a scene once its screen lands |
| `solar_panel` | Open sky above it, a Heater or Charging Pad touching it, and a cable pulling from it |
| `steam_turbine` | Ice and Carbon Flakes in by funnel, the tank filling, and why it stops |
| `solar_tracker_mk2` | Upgrading a tracker with a High-Output Solar Sail, and one Mk II turning an alternator |
| `solar_tracker` | The first rotation: open sky above it turns a press, a roof stops it, and an alternator on it gives the first Forge Energy |
| `sliding_hatch` | Building a door from many hatches, which way it slides, and redstone holding it open |
| `iris_hatch` | Laying segments in a square, the iris opening from the middle, and partway from a computer |
| `artificial_mass` | A ship with two of them drawn to a Gravity Generator's field and stopping when a lever switches them off; worth a scene once the pull lands |
| `asteroid_tug` | On a ship, facing a rock: redstone or a sneak-use grabs it and the ship carries it, off again lets go; too big a rock is refused |
| `gravity_generator` | Point and plane fields, the face it stands on, the radius and power; worth a scene once its pull lands |
| `hull_battery` | A Hull Battery on a run of wired plates: charged from a Solar Panel at one end while the run is fuller, then lighting the lamps along it once the panel is in shadow |

Not worth a scene: `ship_light` (the Hull Lamp and Light Strip; the goggles say why one is dark), `wired_plate` (the Wired Hull Plate; a right-click and the goggles say its charge), `dust_tank` (the Dust Tank; a click stores, a sneaking click takes back, and the action bar and goggles say how much), `vessel_sensor` (the Vessel Sensor; a cable feeds it and a computer reads it, `getEnergy()` says its charge). Inert or not worth a scene: `kinetic_drive_base` and `payload_chamber` (old Mass Driver blocks, kept for old worlds), `relic_locker` and `relic_core` (found in wrecks, not built), `dense_core` (found at the middle of a big asteroid; its small field has no settings).

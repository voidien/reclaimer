# Ponder catalog

Every Ponder scene, every rig that could become one, and every machine that has neither. Hold W over an item in the game to play a scene. `PonderCatalogTest` fails when a scene, a structure or a block entity is missing from this file, so add yours in the same PR.

Structures are written by `tools/ponder_structures.py` to `assets/void_reclaimer/ponder/`. How to add a scene is in `docs/design/machines-and-materials.md`, "Ponder scenes".

## Scenes
| Item | Structure | Title |
|---|---|---|
| Electrolyzer | `electrolyzer` | Splitting Water with the Electrolyzer |
| Spinner | `spinner` | Spinning Graphite into Carbon Thread |
| Cloud Siphon | `cloud_siphon` | Condensing a Dust Cloud |
| Chemical Thruster | `chemical_thruster` | Pushing a Ship with a Chemical Thruster |
| Heater | `heater` | Heating a Basin with the Heater |
| Quantum Receiver | `quantum_receiver` | Drawing Power from the Dyson Sphere |
| Probe Launcher | `probe_launcher` | Firing a Probe Launcher |
| Relay | `relay` | Carrying a Signal with Relays |
| Charging Pad | `charging_pad` | Charging Helper Drones |
| Backup Core | `backup_core` | Coming Back with a Backup Core |
| Uplink Seat | `uplink_seat` | Running a Remote Shell from an Uplink Seat |

## Rigs
A rig is a structure a GameTest runs for real, in deep space with a real motor (`gametest/Rigs`), so a scene built on it shows something a test has proved.

| Rig | Runs | Test | Scene |
|---|---|---|---|
| `press` | Every pressing recipe, on a Mechanical Press over a Depot | `PressRigGameTests` | None yet |
| `assembly` | Every Sequenced Assembly recipe, on a belt under a Deployer, a Press and a Spout | `AssemblyRigGameTests` | None yet |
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
| `terraforming_spire` | The tower's shape and what a pulse burns |
| `data_monolith` | The ghost, printing it, power and the slots |
| `shield_pylon` | The ghost, the tunnels, which way the shaft runs |
| `cargo_railgun` | Linking the two ends with a Sensor Card |
| `railgun_catcher` | Power to catch, slots for funnels and pipes |
| `station_core` | Assembling a station |
| `docking_clamp` | Alignment between two ships |
| `helm` | What it steers and how a ship is assembled |
| `ion_thruster` | How it differs from the Chemical Thruster |
| `rcs_thruster` | Side push on a ship |
| `gyroscope` | Turning a ship with Forge Energy |
| `bio_engine` | Fuels, and that it only fires on Earth |
| `airship_propeller` | Rotation and thin air |
| `holo_projector` | Readouts, and sneak-use to pick one |

Inert or not worth a scene: `kinetic_drive_base` and `payload_chamber` (old Mass Driver blocks, kept for old worlds), `relic_locker` and `relic_core` (found in wrecks, not built).

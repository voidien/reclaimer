# Ponder catalog

Every Ponder scene, every rig that could become one, and every machine that has neither. Hold W over an item in the game to play a scene. `PonderCatalogTest` fails when a scene, a structure or a block entity is missing from this file, so add yours in the same PR.

Structures are written by `tools/ponder_structures.py` to `assets/void_reclaimer/ponder/`. How to add a scene is in `docs/design/machines-and-materials.md`, "Ponder scenes".

## Scenes
| Item | Structure | Title |
|---|---|---|
| Solar Tracker and Create's Crushing Wheel (a scene on each) | `crusher_line` | Crushing Wheels on One Solar Tracker (the replay of 2026-11-25: the tracker turns one way and the wheels need opposite ways; a chain of two small Cogwheels and a Large one is the reverse; the rig below) |
| Wafer Mould, Quartz Wafer and Create's Spout (a scene on each) | `wafer_cast` | Casting a Quartz Wafer (a Spout over a Depot that holds a Wafer Mould: the mould stays, the wafer comes out of the Depot; an empty Depot casts nothing) |
| Electrolyzer | `electrolyzer` | Splitting Water with the Electrolyzer |
| Spinner | `spinner` | Spinning Graphite into Carbon Thread |
| Cloud Siphon | `cloud_siphon` | Condensing a Dust Cloud |
| Chemical Thruster | `chemical_thruster` | Pushing a Vessel with a Chemical Thruster |
| Heater | `heater` | Heating a Basin with the Heater |
| Heater (a second scene) | `fan_line` | Blasting Metallic Grains with a Fan and a Heater (the replay of 2026-11-24's line: a Solar Tracker with an Encased Fan on its end that pulls, a lit Heater two blocks out in the fan's line, the Depot one block under the air's path between them; the rig below) |
| Solar Tracker | `solar_tracker` | Turning Shafts by Sunlight |
| Solar Tracker Mk II | `solar_tracker_mk2` | Making Forge Energy with a Solar Tracker Mk II |
| Quantum Receiver | `quantum_receiver` | Drawing Power from the Dyson Sphere |
| Probe Launcher | `probe_launcher` | Firing a Probe Launcher |
| Relay | `relay` | Carrying a Signal with Relays |
| Charging Pad | `charging_pad` | Charging Helper Drones |
| Solar Panel | `solar_panel` | Making Forge Energy with Solar Panels |
| Swarm Dish | `swarm_dish` | Taking Power from the Dyson Swarm |
| Helper Drone (the item) | `helper_drone` | Ferrying Items with a Helper Drone |
| Backup Core | `backup_core` | Coming Back with a Backup Core |
| Steam Turbine | `steam_turbine` | Turning Shafts with a Steam Turbine |
| Uplink Seat | `uplink_seat` | Running a Remote Shell from an Uplink Seat |
| Cargo Railgun, and the Railgun Catcher (`railgun_catcher`) | `cargo_railgun` | Sending Cargo by Railgun |
| Ion Thruster (`ion_thruster`), RCS Thruster (`rcs_thruster`) and Gyroscope (`gyroscope`) | `ship_parts` | Flying a Vessel on Forge Energy |
| Bio Engine | `bio_engine` | Flying on Earth with a Bio Engine |
| Airship Propeller | `airship_propeller` | Pushing an Airship with a Propeller |
| Holo Projector | `holo_projector` | Showing Words with a Holo Projector |
| Hull Camera (`hull_camera`), Video Screen (`video_screen`) and Feed Card (one scene on each) | `camera_feed` | Watching a Hull Camera on a Video Screen (`cam-help`: the camera looks out from its face and has a number; a Feed Card used on it links it; four screens join into one 2 by 2 picture; the card used on them shows the camera; with a HUD Link Mk II the card pins a private panel on a wall. Ponder's own level draws no live feed, so the screens show "CAMERA 1"; each claim is a test of `CameraHintGameTests`, `VideoScreenGameTests` or `WallPinGameTests`) |
| Terraforming Spire | `terraforming_spire` | Healing Earth with a Terraforming Spire |
| Launch Controller | `launch_controller` | Launching to the Dyson Sphere |
| Launch Controller and Solar Tracker Mk II (a second scene on each) | `launch_power` | Powering a Launch Controller with One Solar Tracker Mk II (the Mk II's 32 RPM and 2,048 SU, the controller's 64 RPM minimum at 32 SU per RPM, and the Large Cogwheel and small one on the diagonal that gear it up two to one; the rig below) |
| Data Monolith | `data_monolith` | Raising a Data Monolith |
| Helm | `helm` | Flying a Vessel from the Helm |
| Gravity Generator | `gravity_generator` | Bringing Gravity Back with a Gravity Generator |
| Asteroid Tug | `asteroid_tug` | Towing a Rock with an Asteroid Tug |
| Shield Pylon | `shield_pylon` | Charging a Shield Pylon |
| Artificial Mass | `artificial_mass` | Pulling a Vessel by Gravity with Artificial Mass |
| Five Sequenced Assembly parts (see Rigs) | `assembly` | Making Parts by Sequenced Assembly |
| Zero-G Precision Frame | `assembly_line` | Making a Part in One Pass (the showcase's one-pass line for its recipe, which `factory_run_assembly` runs; not a rig) |
| Swarm Satellite Payload | `payload_line` | Making Swarm Satellite Payloads on One Belt (the 11-23 playtest's line of 14 stations, three Solar Trackers at the head for the first eight machines (640 SU at 16 RPM; one tracker gives 256), one after each Spout, the belt's own tracker in front of its start through a pair of Cogwheels that turn it round, and a funnel against the launch ring; a rig, the last row below) |
| Create's Andesite Funnel and Mechanical Belt (a scene on each) | `belt_end` | Catching What a Belt Carries (the replay of 2026-11-27: nothing falls in zero-G, so a chest past a belt's end catches nothing; a funnel in the cell past the end takes nothing and the item waits on the belt; a funnel over the belt's last block, mouth back along the belt, on a chest one block up fills the chest; a sneak-use sets the funnel on the chest's face, in flight too) |
| Dyson Shell Truss Module | `truss_line` | Making Dyson Shell Truss Modules on Two Belts (the 11-23 playtest's truss line: 15 stations on a belt of its own, the Frames' one-pass line on a second belt, and a Fluid Tank, pump and pipe to the three Spouts, clear of the Solar Trackers; not a rig, and nothing in it runs) |
| Carbon Paste, Silicon-Carbide Slurry, Doped Silicon Ingot | `heater` | Mixing Parts in a Basin |
| Station Core (`station_core`) and Docking Clamp (`docking_clamp`) | `station` | Building a Station and Docking at It |
| Hangar Cradle | `hangar_cradle` | Parking a Vessel on Hangar Cradles (a ship drawn down on a pad of nine and let go, a lamp on its comparator, a lever that switches it off) |
| Docking Clamp (`docking_clamp`), Docking Collar (`docking_collar`) and Hangar Cradle (`hangar_cradle`) (a second scene on the first and the last) | `dock_fill` | Filling and Emptying a Docked Vessel (a pump and a battery at a clamp fill and charge the vessel it holds; a wrench turns it round and the pump draws the vessel's tank empty; goggles; the scene moves the fluid itself) |
| Mag Clamp | `mag_clamp` | Pulling a Vessel in with a Mag Clamp (a lever switches it on, a wreck two blocks off is pulled in, moves with the ship and is let go) |
| Repair Bay (`repair_bay`) and Repair Bay Frame | `repair_bay` | Mending a Vessel in a Repair Bay (a box of five, what pays, and a small ship held while a crack is mended and a lost plate put back) |
| Jump Drive | `jump_drive` | Jumping a Vessel with a Jump Drive (what it moves, its charge, the list of places at the drive and at the Helm, the jump, and what stops one) |
| Matter Extractor | `matter_extractor` | Drawing Matter from a Black Hole (the casing and how it forms, its power, where its vessel must be, and what comes out) |
| Station Anchor | `station_anchor` | Holding a First Station Still with a Station Anchor |
| Blueprint Printer | `blueprint_printer` | Printing a Blueprint |
| Hull Battery | `hull_battery` | Storing a Vessel's Power in a Hull Battery |
| Iris Hatch | `iris_hatch` | Building an Iris from Iris Hatch Segments |
| Sliding Hatch | `sliding_hatch` | Building a Door from Sliding Hatches |
| Hangar Door | `hangar_door` | Folding a Hangar Door Away (the zigzag and the two halves, the wrench, painting it with a hull plate, and what makes the halves fold in a zigzag) |
| Fabricator | `fabricator` | Crafting in Space with the Fabricator |

## Rigs
A rig is a structure a GameTest runs for real, in deep space with a real motor (`gametest/Rigs`), so a scene built on it shows something a test has proved.

| Rig | Runs | Test | Scene |
|---|---|---|---|
| `press` | Every pressing recipe, on a Mechanical Press over a Depot | `PressRigGameTests` | None yet |
| `assembly` | Every Sequenced Assembly recipe, on a belt under a Deployer, a Press and a Spout | `AssemblyRigGameTests` | `assembly`, for the five parts it makes: Zero-G Precision Frame, Atmospheric Catalyst Core, Shell Truss Module, Swarm Satellite Payload, High-Output Solar Sail |
| `deployer` | Every deploying recipe, on a Deployer over a Depot | `DeployerRigGameTests` | None yet |
| `fan` | Every fan recipe, on an Encased Fan blowing through water, lava or powder snow onto a Depot | `FanRigGameTests` | None yet |
| `fan_line` | Metallic Grains blasted on a real Solar Tracker's 16 RPM: the fan on the tracker's west end, which pulls, the Heater lit two blocks out in its line, the Depot one block under the air's path; the two layouts that blasted nothing in the replay (the Depot in the air's own line; the Heater next to the fan); and the fan on the tracker's other end, which pushes, so the Heater goes first | `FanLineGameTests` | `fan_line` |
| `mixer` | Every unheated mixing recipe | `BasinRigGameTests` | None yet |
| `mixer_heated` | Every heated and superheated mixing recipe, on a Blaze Burner | `BasinRigGameTests` | None yet |
| `compactor` | Every compacting recipe, on a Press over a Basin | `BasinRigGameTests` | None yet |
| `millstone` | Every milling recipe | `GrindRigGameTests` | None yet |
| `crusher` | Every crushing recipe, on two wheels feeding a Depot | `GrindRigGameTests` | None yet |
| `wafer_cast` | A real Spout over a Depot: it casts a Quartz Wafer into a Wafer Mould on the Depot, the mould stays and the wafer is the Depot's result, an empty Depot casts nothing | `WaferCastGameTests` | `wafer_cast` |
| `crusher_line` | Two Crushing Wheels on one real Solar Tracker: the east wheel on its line, two small Cogwheels and a Large one carrying the turn to the west wheel, which they reverse; a Raw Ice Shard put in the gap comes out as Crushed Cryo-Ice on the Depot | `CrusherLineGameTests` | `crusher_line` |
| `payload_line` | The belt line of the 11-23 playtest on real trackers: three at the head turn the first eight machines (640 SU asked, 256 given by each tracker), one tracker each for the two sections after a Spout, the belt's tracker in front of its start turning it east through two small Cogwheels, an item put on the belt goes east; with two head trackers the first machines overstress, and a tracker straight on the belt's shaft runs it backward | `PayloadLineGameTests` | `payload_line` |
| (built in code) | A belt's end, three ways (the replay of 2026-11-27, findings 78 and 81; row `n1127a-belt-end-catch`): a four-block belt on a creative motor with a nugget on it. A chest past the end catches nothing and the nugget hangs loose; a funnel in the cell past the end takes nothing and the nugget waits on the belt; a funnel over the belt's last block, mouth back along the belt, on a chest one block up, fills the chest; a Basin in the cell past the end, on the belt's level, takes the item with no funnel | `BeltEndCatchGameTests` | `belt_end` (its own structure, a three-block belt) |
| `launch_power` | A real Solar Tracker Mk II and a Launch Controller: geared up two to one by a Large Cogwheel and a small one on the diagonal, the controller turns at 64 RPM the other way from the Mk II, not overstressed, and winds up; straight on the Mk II's shaft it turns at 32 and winds up nothing | `LaunchPowerGameTests` | `launch_power` |

## Machines with no scene
Blocks with a block entity. Every one that teaches something has a scene now (i080's last, the Fabricator's, is above); the rest:

Not worth a scene: `dome_glass` (a block of a glass dome; the Dome Builder shows the dome before it puts it up, and its tooltip says the rest), `intake` (the Intake; it works only on a vessel that flies through a cloud, and its goggles say what it lacks), `hull_link` (the Hull Redstone Link; it works as Create's Redstone Link in Create's own scene), `shelf` (the shelves and tool racks; a click puts one thing on and an empty hand takes it off, as on the Table), `stowage` (the Crew Locker, Medicine Cabinet, Parts Shelf and Cargo Crate; a right-click opens them as a chest), `bunk` (the Bunk; a click lies down and gets up, and its goggles say whether it charges), `suit_rack` (the Suit Rack; one click swaps the sets, and its tooltip says the rest), `alarm_panel` (the Alarm Panel; a press and the tooltip say it all), `ship_light` (the Hull Lamp, Light Strip, Nav Light and Alarm Light; the goggles say why one is dark), `wired_plate` (the Wired Hull Plate; a right-click and the goggles say its charge), `marking` (the Marking; its line under the name and the wheel say all of it), `stenciled_plate` (a hull plate with markings painted into its sides; the Stencil's two lines and the wheel say all of it), `carved_block` (the Carved Block; the Plate Carver makes it, and a scene of the carver would show it), `cover_frame` (the three Cover Frames; a click with a block covers one, a sneaking wrench takes it off, and the tooltip says both), `dust_tank` (the Dust Tank; a click stores, a sneaking click takes back, and the action bar and goggles say how much), `registry_plate` (the Registry Plate; it shows its vessel's name on its face, and its item's line says how plates join), `storage_label` (the Storage Label; it shows its filter on its face; a scene of it steering a Fabricator's output is worth making, now that it does), `greenhouse` (the Greenhouse; water in and sun on its top, and the goggles say why it makes nothing), `vessel_sensor` (the Vessel Sensor; a cable feeds it and a computer reads it, `getEnergy()` says its charge), `engine_bell` (the Engine Bell; placed side by side they join, and it glows by itself), `strapped_fuel_tank` (the Strapped Fuel Tank; a pipe or a bucket fills it, pieces in a line join, and the goggles say how much it holds), `table` (the Table; a click lays an item on it, an empty hand takes it back, and its tooltip says both), `wall_screen` (the Wall Screen; a thin Video Screen, which has the scene, and an empty hand changes its picture), `floating_clutter` (Floating Clutter; it drifts, and an empty hand changes it), `folded_solar_wing` (the Folded Solar Wing; a right-click unfolds it and says what is in its way, and the goggles say what it makes), `crew_station` (the Crew Station; a click sits you down, and the pilot's lines and the action bar say who flies and which key asks). Inert or not worth a scene: `kinetic_drive_base` and `payload_chamber` (old Mass Driver blocks, kept for old worlds), `relic_locker` and `wreck_door` (a wreck's Sealed Door; found in wrecks, and a click on it says why it stays shut), `relic_core` (found in wrecks, not built), `dense_core` (found at the middle of a big asteroid; its small field has no settings), `dust` (a pool of dust an open pipe end pours; it only stands where it was let out).

A scene to come: `air_vent` (the Air Vent; filling a room and finding its hole, with the last PR of room air), `airlock_panel` (the Airlock Panel; its two doors taking turns make a good scene), `powered_press` (the Powered Press; its scene comes with its last PR), `recycler` (the Recycler; the same).

# Showcase: Bodies and remote control

The exhibits of this wing ([README](README.md)). `ExhibitsListedTest` fails if an exhibit has no row here.

| Slot | Id | Span | Shows | Supplies |
|---|---|---|---|---|
| 0 | `shell_drone` | 1 | A full Drone, parked as a Remote Shell for whoever built it, tinted warm | Drone Shell |
| 1 | `shell_mech` | 1 | A full Mech shell, tinted green | Mech Shell |
| 2 | `shell_ship` | 1 | A full Ship shell, side on: brass casing with copper, Ark White, Mind Black, Hazard Stripes and Fugitive Rust sections, two accents | Ship Shell |
| 3 | `shell_shuttle` | 1 | A full Shuttle shell, side on, tinted blue | Shuttle Shell |
| 4 | `shell_titan` | 2 | A full Titan shell, about 61 blocks long, side on along the row | Titan Shell |
| 6 | `uplink` | 1 | The Uplink Seat rig and a line of dark Relays: sit to link to any shell of this wing | Creative energy |
| 7 | `relay_network` | 1 | The Relay rig, and a Holo Projector mapping the level's relays | Creative energy |
| 8 | `wreck` | 1 | A dead shell (a wreck) holding a few parts and metal, ownerless, to salvage by hand | Salvage Tool |
| 9 | `parts_locker` | 1 | Chests with one of every section and module item, found by their data components | Body Blueprint |
| 10 | `backup_core` | 1 | The Backup Core rig on a platform; the label explains respawning and charging | Backup Core |
| 11 | `tether` | 1 | A Tether Anchor on a post | Tether Anchor |
| 12 | `helper_drones` | 1 | The Charging Pad rig, two parked Helper Drones with no job, a stone chest, an empty one, and asteroid rock with its chest | Creative energy, two Helper Drones |
| 13 | `probe_launcher` | 1 | The Probe Launcher rig, motor stopped, facing east | Probe Casings, four Launcher Coils, a Drone Shell and a Relay as payloads, creative energy |

Every shell and the wreck have a lasting id (`Site.entityId`) and are tagged, so a rebuild stands one of each. A rebuild also replaces a shell that was linked to and woken from (it comes back untagged), and gives the fresh shell a link number above the owner's list, so it is not taken for an old copy. A shell the owner is linked into is left alone.

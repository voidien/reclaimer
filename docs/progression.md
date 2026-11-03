# Progression

The record of how the game unlocks, for the owner, every session and every agent. Read this before changing a recipe, a milestone or a gate, and keep it current in the same PR. Three files work together:

- **This file**, kept by hand: where survival stops, the order of play, gates that aren't recipes, and every decision with its status.
- **`docs/recipes.md`**, written by `python3 tools/progression.py`: every recipe, what it costs, what opens it and which rig runs it. `tools/verify.sh` and CI fail if it's stale.
- **`docs/reachability.md`**, written by `python3 tools/reachability.py` in about a second: what a survival player can really get. Add a scenario to ask what a change would open before building it. Commands can't answer this, which is how the holes below stayed hidden.

`docs/ponder-catalog.md` tracks Ponder scenes and rigs. The Progression Map is the same data as a page: https://claude.ai/artifact/SQg5xtaspgjtRoVzaJ4CcE. Rebuild it with `python3 tools/progression.py --page <file>` and publish that file to the URL. The owner's picks are saved there, in the `picks` collection.

## Where survival stops
At Expansion. Starship can't be reached, so nothing after it can be. Each hole below stops it alone.

| Hole | What's missing | Status |
|---|---|---|
| Create machines | The Replicator makes no Create item, there's no crafting surface, and space has no wood, stone, andesite or kelp | Decided in outline, details open |
| Rotation and Forge Energy | Nothing makes either, so the Cloud Siphon, Electrolyzer, Spinner, Launch Controller and Charging Pad can't run | Decided, needs an interview |
| Heat | A Blaze Burner needs a Blaze, and the Nether is locked. This also stops water, which comes from melting ice in a heated Basin | Decided, needs an interview |
| Packed Ice | It needs Powder Snow, which doesn't exist, so there's no Coolant Frame Plate | Decided, ready to build |
| Electron Tubes | Tubes need crushing, and Crushing Wheels need Tubes | Decided in outline, details open |

## The order of play
| Step | Milestone | How it's reached | Opens |
|---|---|---|---|
| 1 | Awakening | Coming online, with 25 Metallic, 30 Silicate and 5 Carbon | Dust Sensor, Thruster Mk I, Rotor Arm, Scaffold |
| 2 | First Dust | Gather any dust | Drone Kit, Core Mk I, tools, raw items |
| 3 | First Structure | Place 10 blocks | Tether Anchor, Brass Trim |
| 4 | Diversified | Gather three kinds of dust | Backup Core, Solar Core, Electrolyzer, Spinner, Cloud Siphon |
| 5 | Expansion | One kind of dust full to capacity | The Mech, Mk II parts, Mining Laser, Prospector, Uplink Seat. Storms begin |
| Any time | Schematics | Used from wrecks | Six old parts and four paints |
| 6 | Starship (locked) | Hold one of each nebula chain's four items | Ship, Shuttle, Core Mk III, stations, portal parts, Spire |
| 7a | Dyson tier 3 (locked) | 50 trusses launched | Titan, Core Mk IV |
| 7b | Earthfall (locked) | Step onto ruined Earth | Aeronautics, airship kit, Monolith |
| 8 | Restoration (locked) | 16 sectors healed | Shield Pylon, Pylon Stone, Shield Cell |
| 9 | Climate Shield (locked) | Four charged pylons | The next act |

Create recipes have no milestone of their own: having the machines is the gate.

## Gates that aren't recipes
| Gate | Rule |
|---|---|
| Core tier | A section or module can't be above the core's tier. Mech parts are 2, Ship and Shuttle 3, Titan 4 |
| Body size | Mining Laser, Thruster Mk II, Runaway Thruster and Deflector need a Mech or bigger. Ion Drive, Uplink Module and Gyro Stabiliser need a Ship or bigger |
| Dust capacity | Dust is paid when a job starts, so a body can only buy what it can hold: 200 plus its pods and Compressors |
| Portal | A frame is 3 to 32 blocks across inside. Ship and Titan stay in orbit |
| Spire | On Earth, in a sector not yet healed |
| Monolith | On healed ground, one to a sector |
| Pylons | Corner sectors, once 16 sectors are healed and a Monolith is raised |
| Blueprints | They never take items, so recipes with item inputs are queued by hand |

## Decisions (owner's answers, 2026-11-02)
**Status:** Ready means settled and small enough to build once the owner says go. Open means a question is waiting. Done means landed.

| Topic | The owner's answer | Status |
|---|---|---|
| Create machines | The Replicator makes basic resources. More complex Create and Void Reclaimer items need a more complex machine | Open: what that machine is |
| When they open | First Dust, and a new milestone for the first factory | Open: how the two fit |
| Rotation and FE | A new block that turns sunlight into rotation, and steam. Mostly rely on a Create electric mod | Open: interview for the block |
| Heat | Our own heater block that Create treats as a Burner | Open: interview for the block |
| Packed Ice | A Basin recipe: Raw Ice Shards compact into Packed Ice. Some asteroids should also hold ice, packed ice, snow and powder snow | Ready for the recipe. Open: the asteroid blocks |
| Electron Tubes | Not basic, so not from the Replicator: their own machinery | Open: what breaks the circle |
| Global packs | No dependency: a docs line and one test | Ready |
| Quest book | An Objectives panel in the Logs tab, built on milestones | Ready |
| Block info | Optional Jade plugin and Create goggle tooltips on our machines. Also look into Jade Sable Compat | Ready |
| Chain recipes | Hide them in JEI until they're open | Open: tied to the factory milestone |
| Unused materials | Give High-Output Solar Sail and Silicon-Carbide Coating a use | Open: what use |
| Earth and the Sphere | The portal needs a Dyson tier | Open: which tier |
| Launch Controller | Move it to Starship | Ready |
| Monolith log gate | Remove it | Ready |
| The Mech | Make Expansion a requirement of Starship | Ready |
| Pylons | Require a Quantum Receiver's rotation | Open: how a pylon can tell |
| Satellites | Give tiers 1 and 2 an unlock of their own | Open: what they unlock |
| Climate Shield | Keep its size, and let helper drones or Create make the stone | Open: which |
| Expansion goal | A fixed 200 of one dust, and count dust gathered in total | Open: how the two fit |
| Dyson tier 4 | Keep it as a long goal and add a reward | Open: what reward |

**The owner's notes on pace, none of it settled yet:**
- **Fly into a cloud:** dust seems slow.
- **Gather three kinds:** this can take a while. That isn't bad in itself, but at the very beginning, with nothing else to do, it's boring.
- **Place 10 blocks:** why are players building? Scaffold is the only block so far, and there's no reason to build yet.

## Found by running rigs
- **A press eats two key materials.** On a Depot, Carbon Paste goes past Carbon Composite Plate to an Andesite Propeller, and a Refined Metal Nodule past Micro-Alloy Sheet to a Steam Vent, because a press runs again on whatever it just made. Open: moving the Earth-flight routes to Basin compacting would stop it.

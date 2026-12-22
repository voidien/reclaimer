# Progression

The record of how the game unlocks, for the owner, every session and every agent. Read this before changing a recipe, a milestone or a gate, and keep it current in the same PR. Three files work together:

- **This file**, kept by hand: where survival stops, the order of play, gates that aren't recipes, and every decision with its status.
- **`docs/recipes.md`**, written by `python3 tools/progression.py`: every recipe, what it costs, what opens it and which rig runs it. `tools/verify.sh` and CI fail if it's stale.
- **`docs/reachability.md`**, written by `python3 tools/reachability.py` in about a second: what a survival player can really get. Add a scenario to ask what a change would open before building it. Commands can't answer this, which is how the holes below stayed hidden.

`docs/ponder-catalog.md` tracks Ponder scenes and rigs. The Progression Map is the same data as a page: https://claude.ai/artifact/SQg5xtaspgjtRoVzaJ4CcE. Rebuild it with `python3 tools/progression.py --page <file>` and publish that file to the URL. The owner's picks are saved there, in the `picks` collection.

## Where survival stops
Nowhere on paper since the Solar Tracker (2026-11-08): `docs/reachability.md` reaches all four Starship items, the three dust payloads and 438 Create items in today's game. Until then survival stopped at Expansion. Each hole below stopped it alone; a played run is still to come.

| Hole | What's missing | Status |
|---|---|---|
| Create machines | The Replicator makes no Create item, there's no crafting surface, and space has no wood, stone, andesite or kelp | Decided: the Fabricator |
| Rotation and Forge Energy | Nothing makes either, so the Cloud Siphon, Electrolyzer, Spinner, Launch Controller and Charging Pad can't run | Done: the Solar Tracker makes rotation, and the Solar Panel makes Forge Energy (an alternator on trackers or a turbine makes more) |
| Heat | A Blaze Burner needs a Blaze, and the Nether is locked. This also stops water, which comes from melting ice in a heated Basin | Done: the Heater, at First Dust |
| Packed Ice | It needs Powder Snow, which doesn't exist, so there's no Coolant Frame Plate | The Basin recipe is done (4 Raw Ice Shards); rock that holds it is built (`asteroid_packed_ice`, a vein in `asteroid/BuiltinVeins`) |
| Electron Tubes | Tubes need crushing, and Crushing Wheels need Tubes | Decided: Fabricator and rock |

## The order of play
| Step | Milestone | How it's reached | Opens |
|---|---|---|---|
| 1 | Awakening | Coming online, with 25 Metallic, 30 Silicate and 5 Carbon | Dust Sensor, Thruster Mk I, Rotor Arm, Scaffold |
| 2 | First Dust | Gather any dust | Drone Kit, Core Mk I, tools, raw items, Backup Core, Dust Tank (2026-11-14, in the Replicator, placeholder price), Storage Link Cable (2026-11-16, in the Replicator, placeholder price) |
| 3 | Diversified | Gather two kinds of dust | Solar Core, Electrolyzer, Spinner, Cloud Siphon |
| 4 | First Structure | A first base: make a Backup Core and place 10 blocks for its platform. The core takes all four dusts, so this comes once they are gathered | Tether Anchor, Brass Trim |
| 5 | Expansion | Gather 200 of one kind of dust | The Mech, Mk II parts, Mining Laser, Prospector, Uplink Seat. Storms begin |
| Any time | Schematics | Used from wrecks | Six old parts and four paints |
| Any time | Discoveries | Find a kind of discovery: come within 256 blocks of a comet, rogue wreck, rock shower, cloud bloom or wreck surfacing while it is under way (`found_comet` and the rest, criterion `discovered`, orders 400 to 404; `discovery-log`, 2026-12-20). Not objectives: they are found, not aimed at | That kind's Codex page under Discoveries, nothing else |
| 6 | Starship (locked) | Expansion, and hold one of each nebula chain's four items | Ship, Shuttle, Colossus pieces and shell, Core Mk III, stations, Gravity Generator (it takes a Dense Core, dug from the middle of a big asteroid), Launch Controller, Spire, Greenhouse |
| 6b | Dyson tier 2 (locked) | 51 satellites launched | Portal frame and igniter, Cargo Railgun and catcher, Solar Core Mk III, Matter Extractor (black holes Phase 6; placeholder price with 4 Void Alloy, row `n1130a-bh6-price`) |
| 7a | Earthfall (locked) | Step onto ruined Earth | Aeronautics, Offroad wheels, airship kit, Monolith |
| 7a | The first truss | Dyson tier 2, and one truss module launched (the owner's answer of 2026-11-24, Running page row `n1123o-receiver-card`: a milestone with a log and an objective, in place of the hint card) | Nothing; its log names the Quantum Receiver, which gives rotation from the first truss |
| 7b | Dyson tier 3 (locked) | 50 trusses launched, counted only once Dyson tier 2 is reached; trusses launched earlier count from then on, and a tier once reached is kept (the owner, 2026-12-06) | Titan, Core Mk IV, Jump Drive (Fabricator) |
| 7c | First Green (locked) | The first sector of ruined Earth healed | Bio Engine |
| 7d | Standing (locked) | A Data Monolith rises on healed ground | A log, nothing else |
| 7e | A Hundred Sails, Upkeep, Full Swarm | 100, 250 and 500 Dyson Swarm satellites launched ever, worn-out ones included, each after the one before and the first after Dyson tier 2 (the owner, 2026-12-06, rows `n1206f-swarm-log-*`; `swarm-logs`, 2026-12-08; orders 56, 62 and 104 until the owner's answer of 2026-12-21, row `n1220d-objective-order`, moved the first two after Standing: 67, 68 and 104) | Nothing; three logs in the owner's words |
| 8 | Restoration (locked) | 16 sectors healed | Shield Pylon, Pylon Stone, Shield Cell |
| 9 | Climate Shield (locked) | Four charged pylons | The next act |

Create recipes have no milestone of their own: having the machines is the gate.

**The HUD Link (the owner, 2026-12-14, rows `n1214f-hud-*`; `docs/design/ui.md`, "HUD Link"):** opens at step 2, First Dust, beside the Core Mk I, in the Replicator (8 Metallic, 4 Silicate, 4 Carbon and a circuit, or 12/12/0/4 in dust alone, 30 s; a placeholder price). The item and its recipe are built (`hud-link-item`); the Body tab's socket that fits it comes with `hud-link-fit`, and the HUD waits for it from `hud-gate`. Until a core carries one, the HUD shows only health, energy, the dust meter, the hints, the boot effect and the danger warnings, and the fitted sensors' own markers; waypoints and the rest wait for it. A player already past First Dust in a world made before it gets one free, once (built, `hud-link-old-worlds`: at the first login since, if they own none; it waits for a free slot); the config switch `hud.needsLink` (on) turns the gate off. **The HUD Link Mk II** (`hud-link-mk2`; `docs/design/ui.md`, "HUD Link Mk II and AR"): opens at step 5, Expansion, in the Replicator, made from a HUD Link with two circuits and the Vessel Sensor's dust (30/20/10/20 less the circuits' worth), 60 s, and no dust-alone price (a placeholder price, `n1215j-ar-mk2-recipe`). It counts as a HUD Link and also draws AR; fitted over a Mk I, it gives the Mk I back.

## Gates that aren't recipes
| Gate | Rule |
|---|---|
| Core tier | A section or module can't be above the core's tier. Mech parts are 2, Ship and Shuttle 3, Titan 4 |
| Body size | Mining Laser, Thruster Mk II, Runaway Thruster, Deflector and Uplink Module need a Mech or bigger. Ion Drive and Gyro Stabiliser need a Colossus (by rank, so the Frigate, Shuttle and Titan still take them until they go; `module-sizes`, 2026-12-22) |
| Dust capacity | Dust is paid when a job starts, so a body can only buy what it can hold: 200 plus its pods and Compressors |
| Portal | A frame is 3 to 32 blocks across inside. Ship, Titan and Colossus stay in orbit |
| Spire | On Earth, in a sector not yet healed |
| Monolith | On healed ground, one to a sector |
| Pylons | Corner sectors, once 16 sectors are healed and a Monolith is raised |
| Blueprints | They never take items, so recipes with item inputs are queued by hand |

## Decisions (owner's answers, 2026-11-02)
**Status:** Ready means settled and small enough to build once the owner says go. Open means a question is waiting. Done means landed.

**The early game:** the Replicator makes wood. Asteroids hold the rest. A new **Fabricator** block makes everything complex, from items, dust and energy. There's no crafting table. First Dust opens all of it.

| Topic | The owner's answer | Status |
|---|---|---|
| The Fabricator | No crafting table. Its screen runs vanilla and Create crafting recipes plus our own, for items, dust and energy. It works like Refined Storage or Applied Energistics: a system that hooks into storage, including storage modules on a ship, and auto-crafts through its screen | Designed 2026-11-04 (`docs/design/replicator-and-tools.md`, "Fabricator"). Building: the block, its queue and payment, its screen, our own recipes (`void_reclaimer:fabricating`) and the grid are in; storage links, a computer's crafting and standing orders (auto-crafting) are in; a screen for the orders is next |
| Its first power | The body's energy, as the Replicator does. Forge Energy later makes it faster | Decided |
| What the Replicator makes | Planks and logs. Most other things come from the four dusts and vanilla items, mostly in the Fabricator | Done for wood: oak logs and four oak planks, each for 8 Carbon at First Dust (placeholder prices) |
| When it opens | First Dust opens everything, with no new milestone | Done for the Fabricator itself (30 Metallic, 20 Silicate) |
| Rotation and FE | A new block that turns sunlight into rotation: 128 SU, tuneable in settings. Also steam. Mostly rely on a Create electric mod | Done (2026-11-08): the Solar Tracker, made in the Fabricator at First Dust (3 iron ingots, 2 andesite alloy, a shaft, 10 Metallic and 20 Silicate, placeholder price). 16 RPM and 256 SU (16 SU per RPM: two Mechanical Presses, and four trackers run an alternator; raised from 128 on 2026-11-08, matching a Water Wheel) in deep space's sun, less in dimmer light, nothing in the dark; `solarTrackerRpm` and `solarTrackerStress` in config. The Solar Tracker Mk II (2026-11-08): a tracker, a High-Output Solar Sail and 4 andesite alloy in the Fabricator, so after Starship; 32 RPM and 2,048 SU, enough for one alternator at 32 RPM (`solarTrackerMk2Rpm`, `solarTrackerMk2Stress`). Steam (2026-11-08): the Steam Turbine, our own block, melts ice items (`void_reclaimer:steam_water` data map) and burns Carbon Flakes for 64 RPM and 4,096 SU; Fabricator, 4 copper sheets, a Heater, 2 andesite alloy and a shaft, so after the first trackers. Forge Energy without rotation (2026-11-08): the Solar Panel, 10 FE a tick in deep space's sun, Fabricator at First Dust (2 iron ingots, a redstone, 4 Metallic and 16 Silicate); touching panels share, so a layer is one source |
| Heat | Our own heater block that Create treats as a Burner. Heated runs on Carbon Flakes, superheated on Forge Energy | Done |
| Packed Ice | A Basin recipe: Raw Ice Shards compact into Packed Ice | Done: 4 shards to 1 |
| New asteroid rock | Ice, Packed Ice, snow, Powder Snow, redstone and quartz ore, every type of stone, andesite veins, and other basic ores Create and its addons need | Confirmed 2026-11-04, diamonds, lapis and emerald left out. Done: redstone, Nether Quartz and platinum ore, and 21 asteroid stones, ice and snow (`ModBlocks.STONE_TYPES`), drawn with the real textures, that the Harvester takes out as the real block |
| Electron Tubes | All three: the Fabricator makes Crushing Wheels and Tubes, and asteroids hold redstone and quartz. The Fabricator still needs items, dust and energy | Done: `void_reclaimer:fabricator/electron_tube` (iron, 2 redstone, quartz, 4 Metallic and 4 Silicate for 2 Tubes) and `fabricator/crushing_wheel` (4 andesite alloy, 4 andesite, 12 Metallic and 8 Silicate for 2 Wheels), placeholder prices |
| Components | Plates, motors and circuits, with late ones opening by tier (the owner's answers of 2026-11-05): our own items, which tags over existing items stand in for, made in the Fabricator from dust and items, and found in wrecks | Steps 1 to 3 done (2026-11-14): the kinds (`void_reclaimer:component_kind`), the five items, the stand-in tags, and the Fabricator's `plate`, `motor` and `circuit` at Awakening, `power_cell` at Expansion and `superconductor` at Starship (placeholder prices). Step 4a done (2026-11-14): 19 Expansion Replicator recipes take components in place of part of their dust. Step 4b done (2026-11-14): 10 Starship parts and modules do the same, Core Mk III and the Ion Drive taking a superconductor. Step 4c done (2026-11-14): 10 of the Starship's blocks (thrusters, Helm, Relay, Station Core, Docking Clamp, Tug, Probe Launcher and Casing, Terraforming Spire) take cells, motors, circuits and plates. Step 4d done (2026-11-14): the Ship's 14 sections and the Shuttle's 8, and both Core Kits, do the same. Step 5 done (2026-11-14): wrecks hold components as loot, tier 1 in every wreck, power cells from the medium ones and superconductors from the large ones. Step 4e done (2026-11-14): the Charging Pad, Solar Core Mk II, Launch Controller and the Fabricator's Solar Tracker Mk II take components. Step 4f done (2026-11-14): the Dyson tier 2 parts (Solar Core Mk III, Cargo Railgun, Railgun Catcher) take components too. The early tiers follow one at a time (the owner, 2026-11-16, `n1115e-reprice-early-components`): Awakening done (3 recipes), First Dust done (2026-11-16, `early-components-first-dust`: 13 recipes take plates or a circuit, each keeping its old dust as the second price), First Structure done (2026-11-16, `early-components-first-structure`: all 14 recipes take plates or a circuit, the same), Diversified done (2026-11-16, `early-components-diversified`: 15 of 16 recipes the same; the Wired Conduit's dust covers no component), so every early tier is repriced. Create machines making components and repair costs are next (`docs/design/machines-and-materials.md`, "Components") |
| First iron | Iron ingots from Metallic dust in the Fabricator (the owner's answer of 2026-11-21, `n1121b-first-iron`; asked whether 4 an ingot is balanced, answered: twice a plate's 2, so a pressed ingot never undercuts a plate, and the first tracker and press's dozen ingots take 48 Metallic instead of about a dozen wrecks) | Done (2026-11-21): `void_reclaimer:fabricator/iron_ingot`, 4 Metallic, 2 energy, 40 ticks, open with the Fabricator. Placeholder price |
| Expansion | Gather 200 of one kind in total | Done |
| Diversified | Two kinds of dust, not three | Done |
| First Structure | Build a first base: a Backup Core on a platform | Done: a Backup Core made and 10 blocks placed (`all_of` of `items_made` and `blocks_placed`); the core opens at First Dust |
| A press eats key materials | Move the Andesite Propeller and Steam Vent routes to compacting in a Basin | Done |
| The Mech | Make Expansion a requirement of Starship | Done |
| Launch Controller | Move it to Starship | Done |
| Monolith log gate | Remove it | Done: no such gate exists in the code or the docs (checked 2026-11-04 and again 2026-11-13), so there is nothing to remove |
| Earth and the Sphere | The portal needs Dyson tier 2, 51 satellites | Done |
| Dyson tiers | Tier 2 opens the Cargo Railgun and Solar Core Mk III. Tier 4 opens a last core or thruster, and stays a long goal | Tier 2 done. Tier 1 is answered (the owner, 2026-12-06): the Swarm Dish and a HUD module showing the swarm and the next flare; both are built: the dish (2026-12-08, `swarm-dish-block`: Replicator, placeholder price) and the module, the Swarm Uplink (2026-12-09, `swarm-hud-module`: `replicator/swarm_uplink` at tier 1, a placeholder price) (`docs/design/machines-and-materials.md`, "Dyson Swarm expansion"). Tiers 3 and 4 need tier 2 first (done 2026-12-08, `dyson-tier-reached`: trusses count only from 51 satellites on, and the tier reached is saved). Open: tier 4's part |
| Heavy Salvage Tool | Opens with the Mech at Expansion and needs a Mech; cuts heavy parts free in ship wrecks (IDEA-008, the owner's answers of 2026-12-07, `n1207c-heavy-*`; `docs/design/relics.md`, "Heavy parts and crawlspaces") | Built (2026-12-08, heavy-salvage-tool): `replicator/heavy_salvage_tool` at Expansion, Mech and up; placeholder price, the owner's to set |
| Cargo Relay | Opens at Dyson tier 2 once a player has been to Ruined Earth (IDEA-006, `n1207b-relay-unlock`; `docs/design/ships-and-stations.md`, "Deeper Create addon integration") | Item and launch built (2026-12-09, `cargo-relay-payload`): `replicator/cargo_relay`, Blocks, a placeholder price (80/60/20/60 dust, 2 circuits, a power cell, 4 plates, 120 s). Gate built (2026-12-09, `relay-unlock`): milestone `cargo_relay` ("Two Worlds", order 63), all of `dyson_tier_2` and `earthfall`, an advancement after Earthfall; price to ask |
| Pylons | A pylon checks that a Quantum Receiver drives its rotation network | Done: `#void_reclaimer:pylon_drivers` |
| The Gravimeter | A sensor module that finds black holes, at Starship, from 2 Void Alloy and dust in the Replicator (the owner's answers of 2026-11-14, Black Hole Finding page) | Done (2026-11-14, black holes Phase 3 PR 3): `replicator/gravimeter`, 80 Metallic, 100 Silicate, 40 Ice and 80 Carbon with 2 Void Alloy, 150 s, at Starship (placeholder price) |
| The Orbital Computer | An upgrade put on a Gravimeter and saved on it, at Starship beside it, in the Replicator (the owner's answers of 2026-12-11, the Orbit Instrument Calls page and row n1211b-orbq-form) | Done (2026-12-11, Orbital Computer PR 1b): `replicator/orbital_computer`, titled "Orbital Computer", takes a plain Gravimeter and 1 Void Alloy with 40 Metallic, 50 Silicate, 20 Ice and 40 Carbon, 90 s, at Starship, and gives the Gravimeter back carrying the `void_reclaimer:orbital_computer` component (placeholder price, n1211w-q-orbital-computer-price); its readouts (2026-12-11, PRs 2 to 7): a panel in the warning band, a dotted path and a burn mark while the body flies round a black hole or a giant rock, `getOrbit()` on the Cortex, 0.2 energy a second more while it shows |
| The Survey Probe | A probe payload that finds every black hole within 10,000 blocks of where it lands, and is used up (the owner's answers of 2026-11-14, Black Hole Finding page) | Done (2026-11-14, black holes Phase 3 PR 4a): `replicator/survey_probe`, 40 Metallic, 60 Silicate, 10 Ice and 30 Carbon with a circuit and 2 plates, 45 s, at Starship (placeholder price; a default taken alone: it is used up by each shot, so it costs little more than a casing) |
| Climate Shield | Keep its size. A Create route: compact Ashen Slag and a Micro-Alloy Sheet into Pylon Stone in a Basin | Done: a sheet and 4 slag make 16 |
| Unused materials | Solar Sail goes into the sunlight block or Solar Cores. Coating goes into the Landing Module or Hull Plating Mk II, and into Dyson Trusses | Solar Sail: done, the High-Output Solar Sail goes into the Solar Tracker Mk II. Coating: open |
| The Watch log | A third log from the earlier minds' wrecks, after Handover, finds the black hole nearest the Monolith (the owner's answers of 2026-11-14, Black Hole Finding page) | Done (2026-11-14, black holes Phase 3 PR 5): `relic_log_the_watch`, MIND log 3, tagged `#void_reclaimer:finds_black_hole`. "Still Calling" needs it too |
| The story logs | One log per wreck story, decoded from that story's core: Crossed Out (the survey ship), Half a Hold (the ore freighter), Forty Seats (the lots ship), Bearing Held (the watch post), Standing Order (the unfinished order); the words the owner kept (rows `n1208k-lore-*`) | Done (2026-12-09, `relic-story-logs`): each story is a kind of its own with one log (`relic_log_crossed_out` and the rest, orders 138 to 142), so its core decodes it whatever else is decoded. "Still Calling" needs them too, as it needs every log (open question `n1209m-story-logs-last`) |
| Event Horizon | A milestone with a short log, the first time a body comes within a black hole's pull; it opens nothing (the same answers) | Done (2026-11-14, PR 5): `event_horizon`, given by code (`BlackHoleWatch.watch`), order 55, between Starship and Earth |
| Drawn from the Dark | A milestone with a short log, the first matter a Matter Extractor draws from a black hole (items or dust); each player there gets it: within 32 blocks of the extractor or within the pull of the black hole it works, as Event Horizon (the owner's answer on row `n1130w-first-draw-who`, 2026-11-30; it was every player online), and one who comes later at the next pass that draws while they are there; it opens nothing (the owner's answer on row `n1130a-bh6-milestone`, 2026-11-30: built with Phase 6) | Done (2026-11-30): `first_draw`, given by code (`blackhole/ExtractorMilestone`), order 59, after the first truss and before Earth |
| The Survey Scanner's price | It costs more or opens later, so the Ore Prospector module comes first (the owner's answer of 2026-11-14, the CC track) | Done (2026-11-14, `survey-scanner-price`): `replicator/survey_scanner` takes an Ore Prospector beside its circuit and dust, and still opens at Expansion with the module (`SurveyScannerRecipeTest`). The later milestone, Starship, is still locked |
| Chain recipes in JEI | Hide them until they're open | Open: First Dust now opens the factory, so this hides them for only the first minutes |
| Global packs | No dependency: a docs line and one test | Done: `ExtensionGameTests.aGlobalPackAddsAMilestoneAndARecipe` |
| Quest book | An Objectives panel in the Logs tab, built on milestones | Done: the next three milestones at the top of the Codex's Journal (`replicator/Objectives`, `ObjectivesSync`) |
| The Empty Schematic | Blueprints save a ship with Create's Empty Schematic, made of paper and light blue dye, which space has neither of. Made in the Fabricator, open from the start, from dust alone (a default taken alone, 2026-11-15: Running page row `n1115b-empty-schematic`) | Done (2026-11-15, `empty-schematic-recipe`): `fabricator/empty_schematic`, 2 Silicate and 4 Carbon, placeholder price |
| White Wool | Create's three filters need wool, which space has none of before a village's tribute or healed Earth. Made in the Fabricator from Silicate dust alone, 8 for 2, open from the start (the owner's answers of 2026-12-21, storage sorting) | Done (2026-12-21, `filter-materials`): `fabricator/white_wool`; Create's own filter recipes are unchanged, and 456 Create items can be made where 438 could |
| The Blueprint Printer | Blueprints are filled by the Swarm, then by a printer block from linked storage for FE a block (owner, 2026-11-15). The printer comes from the Replicator at Starship, where ships begin (a default taken alone, 2026-11-15: Running page row `n1115b-printer-unlock`) | Done (2026-11-15, `blueprint-printer`): `replicator/blueprint_printer`, 50/40/20/60 dust, a motor and two circuits, placeholder price |
| The Mag Clamp's recipe | The Mag Clamp block reached `main` with no recipe, so nothing could make it. It comes from the Replicator at Starship, where ships begin, at a price a little above the Docking Clamp's (the owner's answer of 2026-11-16; Running page row `t1116a-mag-clamp-price`) | Done (2026-11-16, `mag-clamp-recipe`): `replicator/mag_clamp`, Blocks, Starship, 90 s, 60/40/20/60 dust (40/28/20/60 with its two motors and a circuit), placeholder price |
| The Repair Bay's recipes | The Repair Bay unlocks with the Docking Clamp: 112/112/40/240 dust with 4 motors, 8 plates and 2 circuits; Repair Bay Frame 8 to a plate (the owner's answers of 2026-12-18) | Done (2026-12-18, `bay-blocks`): `replicator/repair_bay`, Blocks, Starship, 180 s (time a placeholder); `replicator/repair_bay_frame`, 8 for 4/4/0/8 dust and a plate, 10 s (the dust and time placeholders) |
| The Colossus's recipes | The Colossus's pieces and Core Kit come from the Replicator at Starship, beside the Frigate and the Shuttle; the kit costs about 130/100/60/90 dust with 10 plates, a power cell and 2 circuits, 270 s (the owner's answers of 2026-11-19, Colossus Calls page) | Done (2026-11-20, `colossus-recipes`): `replicator/colossus_torso`, `_pelvis`, `_head`, `_hand`, `_back_frame` and `colossus_core_kit`, Parts, Starship; the kit is the Calls' price, the pieces' own prices are placeholders adding up to a little more (`ComponentPricesTest`, `StarshipGameTests`). The Colossus shells wait for PR 5 |
| Block info | Optional Jade plugin and Create goggle tooltips on our machines. Also look into Jade Sable Compat | Done: goggles on ten machines, the Jade plugin (`compat/jade`), and Jade Sable Compat left to players (`ships-and-stations.md`) |

**What the solver says about this plan:** with the Fabricator running crafting recipes and making a Dried Kelp substitute, everything opens: 4 of 4 Starship items and 245 Create items. See `docs/reachability.md`. **Today's game (2026-11-04),** with asteroid rock, the Heater, the Fabricator and its first recipes: 3 of 4 Starship items and 424 Create items. Only Dried Kelp was missing, for belts and the Spout; the Fabricator now makes it from Carbon and Ice dust (`fabricator/dried_kelp`). **Corrected 2026-11-06:** those counts took a Hand Crank, water wheels, a windmill, a Steam Engine with no boiler and an Electric Motor with no power for rotation. With none of them counted (no hand stays on a crank, space has no flowing water or wind, nothing heats a boiler, and Forge Energy needs rotation first), every scenario stops before Starship, as the table above says, and the sunlight block's rotation alone opens all four Starship items.

**The owner's notes on pace:**
- **Fly into a cloud:** dust seems slow.
- **Gather three kinds:** this can take a while. That isn't bad in itself, but at the very beginning, with nothing else to do, it's boring. Answered above: two kinds.
- **Place 10 blocks:** why are players building? Scaffold is the only block so far, and there's no reason to build yet. Answered above: a first base.

## Proposed build order
Proposed to the owner on 2026-11-02 and approved; steps 1, 2 and 4 are built (the table above says what of each). Step 3, the Fabricator as a storage system, is step 5 of the build order, built too (`docs/design/plans.md`, "Build order").

1. **Rule changes, no new blocks:** Diversified at two kinds, Expansion at 200 gathered of one kind, Starship requiring Expansion, the Launch Controller at Starship, no Monolith log gate, the two press routes as Basin compacting, the Packed Ice recipe, the portal at Dyson tier 2, the Cargo Railgun and Solar Core Mk III at tier 2, pylons checking for a Receiver, and the Pylon Stone route.
2. **The blocks that open survival:** the Fabricator, starting with a crafting grid on body energy, then the heater, the sunlight block, new asteroid rock and ores, and Planks and logs in the Replicator.
3. **The Fabricator as a storage system:** storage links, then auto-crafting, after its own decisions page.
4. **Player help:** the Objectives panel, the Jade plugin and goggle tooltips, and the pack test.
5. **Ponders:** turn the rigs into scenes.

**The asteroid tug,** the last of the owner's launcher, railgun and tug answers: the Asteroid Tug block is in the Replicator at Starship (tug PR 1, 2026-11-13; it grabs and tows). No mining while towed (`asteroid/TowedRocks`) and anchoring with a clamp (`RockKeptEvent`) are built too.

**Still open from the same round:** the Fabricator's design and whether hiding chain recipes in JEI is still worth doing. (The unlock for Dyson tier 1 was answered on 2026-12-06: the Swarm Dish and a HUD module, `docs/design/machines-and-materials.md`, "Dyson Swarm expansion".)

## Open questions from the launcher, railgun and tug
From Omen, 2026-11-02. None blocks anything on `main`.

| Question | What's built now | Choice |
|---|---|---|
| **Railgun range.** The answer was "just under a Helper Drone's range at every tier", but a drone has no range rule | `railgun.rangeShare`, 0.9 of a Relay's range at the same Dyson tier: about 1,840 blocks at no tier, 3,690 at tier 1, 18,400 at tier 2, 254,000 at tier 3 and 18 million at tier 4 | Is this what the owner meant? It's one config number |
| **Crate crash.** A crate nothing catches: no Catcher, no power or no room | It comes down whole as a Cargo Crate, so the only cost is fetching it | Should a crash destroy part of it? |
| **Fired Relay.** It lands with about 100 seconds in its buffer, and `probe.loadSeconds` holds its chunk for 60 | It unloads still lit, stays a live node, and goes dark about 40 seconds after something next loads that chunk, so flying past your own Relay can kill it | Leave it, or hold the chunk for the full 100 seconds so it goes dark before unloading. The second is one config number |
| **Blind fire.** "Turning the block with Create rotation" was read as a launcher on a Swivel Bearing | It fires the way it faces in the world, at full range. On the ground it has only its four placed directions, and it has no barrel of its own. Not yet seen on a real Swivel Bearing in a client | Does this match what the owner meant? |

**Yes or no:**
- **A map marker for a lost crate?** Today its owner gets coordinates in chat and `debug crates` lists it, so a player has nothing lasting to find it by. `railgun/CrateList` already holds the data.
- **A save-order rule in `CLAUDE.md`?** From the railgun review: never drop a saved row that vouches for chunk or entity data inside `LevelEvent.Save`, because `getDataStorage().save()` only queues the write. `Links.saveLevelDataNow` waits for it.

**Decided alone by Omen, for the owner to overrule:**
- The slow-chunk CI run is weekly and by hand, not on every push.
- A click in the hand no longer does anything to an artifact.
- `/kill` can still remove a crate.
- The RCS Thruster now starts with the Precision Mechanism, and the Quantum Receiver with the Composite Plate.

## Found by running rigs
- **A press ate two key materials (fixed).** On a Depot, Carbon Paste went past Carbon Composite Plate to an Andesite Propeller, and a Refined Metal Nodule past Micro-Alloy Sheet to a Steam Vent, because a press runs again on whatever it just made. Both routes are compacting in a Basin now.

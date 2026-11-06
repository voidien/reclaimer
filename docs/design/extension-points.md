# Extension points

Every new extension point is added here in the same change.

**Global packs.** Open Loader and Paxi load a datapack from a folder into every world, and need nothing from us: every data entry below works from one, milestones and recipes included. The GameTest pack is loaded the same way, from outside the world (`GameTestPack`), and `ExtensionGameTests.aGlobalPackAddsAMilestoneAndARecipe` checks that it does. As with any pack, a datapack registry entry such as a milestone needs a world restart, not `/reload`.

| Extension point | Kind | Notes |
|---|---|---|
| `void_reclaimer:dust_kind` | Synced datapack registry (`api.dust.DustKind`) | `color`, `cloud_weight` (0 = never in clouds), `name`, `order` (built-ins 0–3), optional `icon` (a 9x9 GUI sprite id; without one a square in `color` is drawn) |
| `void_reclaimer:milestone` | Synced datapack registry (`api.milestone.Milestone`) | `criterion`, `order`, optional `title`/`hint`/`log_title`/`log_text` |
| `#void_reclaimer:shield_cells` | Item tag | What a Shield Pylon takes |
| `#void_reclaimer:not_fabricated` | Item tag | Items the Fabricator never makes: a crafting recipe whose result is in it is neither listed in its screen nor run. Empty by default (the owner's answer of 2026-11-04) |
| `#void_reclaimer:never_held` | Entity type tag | Entities a Gravity Generator's field on a ship never holds in the ship's frame (`space/hold`); they stay with vanilla's and Sable's movement. Empty by default (`HeldRuleGameTests`, the GameTest pack adds cows) |
| `BodyHoldEvent` (`Enter`, cancellable; `Leave`) | Event (`api.event`) | A body taken into a ship's frame by a field on that ship, or let go. Cancel `Enter` to keep one body out (`HeldRuleGameTests`, a test listener) |
| `ShipMotion` (`api.ship`, with `ShipSample`) | Read API | Each ship's exact recent motion on the server, by Sable's id: place, turn, centre of mass and speeds after each of the last 40 ticks' physics (`latest`, `ago`, `history` oldest first), a point's speed and the acceleration. Backed by `ship/motion/ShipHistory`. In place of a moved event every tick for every ship, the owner's answer of 2026-11-05 (`ShipHistoryGameTests.theHistoryHasAShipsExactMotion` reads it alongside the history) |
| `ShipKeepMovingEvent` (cancellable) | Event (`api.event`) | A slow ship Sable has just put to sleep is about to be set going again at its last speeds (`ship/motion/ShipKeeper`, config `ships.keepMoving`). Cancel to let that ship rest: an addon's parking brake, or a ship it wants still (`ShipKeeperGameTests.anAddonCanLetAShipRest`). `setLinear`/`setAngular` change what it gets back, a drag say (`anAddonCanChangeTheSpeedsGivenBack`); both test listeners act only on ships with the test names. A drift or spin the mod's own code holds still (a Helm's holds) comes as zero, and the event fires only when something is to be given back |
| `ShipHitEvent` | Event (`api.event`) | A fast ship is about to be stopped against the world's blocks or another ship by the sweep of fast ships (`ship/motion/ShipSweeper`, config `ships.sweepFastShips`), just before a physics step, closing at `LEAST_CLOSING` (1 b/s) or more: which ship and which it hit (null for the world), where, the way in, how fast they closed and both masses. Not cancellable, since a ship not stopped passes through. `setBounce` (0 dead stop, the default, to 1) makes them part; `setShare` (by mass by default) changes which loses the speed, an armoured ram say. Which ship is `getShip` depends on sweep order, so an addon looks for its ship on both sides. The sweep's stop rules (`ship/motion/ShipStops`) decide what is asked: a ship pressing one held against the world toward its wall meets it as the wall (infinite mass, share 1) and the held one loses its bounce, squeezed; met side-on it is like any other; a second meeting in a step, and two ships squeezed between walls, stop dead and aren't asked; masses are with any ship it moves together with this step. Call only the setters; a handler that throws is logged and the hit stays a dead stop (`ShipEventGameTests`: a bounce off a wall, two ships bouncing, a share changed, the default share by mass, an armoured ram into a wall, a bouncing push and a heavy bouncing push into a wall, a ship squeezed between a ram and a wall, a bounce swept on its way back; `ShipHitEventTest` for the clamps; the test listener acts only on ships named `vr_test_bounce`, `vr_test_unstoppable` and `vr_test_watch_hit`) |
| `#void_reclaimer:pulled_by_gravity_fields` | Entity type tag | What a Gravity Generator's field pulls besides living things (they always feel it): items, XP orbs and falling blocks. A pack adds arrows, minecarts or its own entities (`GravityGameTests.anEntityTypeInTheTagIsPulled`) |
| `#void_reclaimer:heater_fuel` | Item tag | What a Heater burns to stay heated: Carbon Flakes. Forge Energy superheats it (config `heater`) |
| `PylonChargedEvent` | Event (`api.event`) | Once, when a pylon is fully charged |
| `ClimateShieldRaisedEvent` | Event (`api.event`) | Once, when the Climate Shield goes up: the way into what comes after |
| `void_reclaimer:taught` | Milestone criterion | Reached only through a schematic. `kind` and `min_length` say which wrecks can hold it, so a pack adds a recipe or look found only in wrecks with one data file |
| `void_reclaimer:artifact_trait` | Datapack registry (`api.relic.ArtifactTrait`, server only) | Something an artifact can have: whether it is a buff, and what it adds to which stats |
| `void_reclaimer:artifact_bases` | Item tag | The parts a wreck can hold as an artifact |
| `void_reclaimer:roll_artifact` | Loot function | Turns a loot entry into an artifact for a size of wreck |
| `void_reclaimer:roll_schematic` | Loot function | Picks what a schematic teaches from what the wreck can hold and the finder doesn't know, or gives Void Alloy with nothing left |
| `void_reclaimer:log_decoded` | Milestone criterion | A relic log: reached once `order` logs of `kind` are decoded, with its text as the milestone's log text |
| `void_reclaimer:archive_complete` | Milestone criterion | Every relic log has been decoded |
| `RailgunFiredEvent` | Event (`api.event`, cancellable) | A Cargo Railgun is about to fire. Cancelled, nothing is spent and it reports `refused` |
| `RailgunArrivedEvent` | Event (`api.event`) | A crate has been caught, or has come down beside its Catcher |
| `ProbeFiredEvent` | Event (`api.event`, cancellable) | A Probe Launcher is about to fire. Cancelled, nothing is spent and it reports `refused` |
| `ProbeLandedEvent` | Event (`api.event`) | A probe has put its payload out |
| `RelicLogDecodedEvent` | Event (`api.event`, cancellable) | A Monolith has finished decoding a log. Cancelled, the core or shards stay |
| `void_reclaimer:archive_items`, `void_reclaimer:data_shards` | Item tags | What a Monolith's archive takes, and which of those need several to make a log |
| Cargo Railgun | data component `void_reclaimer:sensor_link`; config section `railgun` | The Catcher a Sensor Card has read, and how far a railgun reaches. |
| Probe Launcher | tags `void_reclaimer:probe_payloads`, `probe_casings`, `launcher_coils`; config section `probe` | What it fires, what a shot uses and what extends it. |
| `void_reclaimer:shield_raised` | Milestone criterion | The Climate Shield is up |
| `void_reclaimer:house_design` | Datapack registry, server only (`api.monolith.HouseDesign`) | `palette`, `layers` (text, a row at a time), `door`. Villagers pick one at random. An unknown letter leaves that block alone |
| `void_reclaimer:station_name_words` | Datapack registry, server only (`api.station.StationNameWords`) | `words`: single words for unnamed stations. Every list is pooled in id order and a station takes one by its id (`station/StationNames`), before or after "Anchor" or "Station" (lang `station.void_reclaimer.name.<anchor|station>.<before|after>`). Changing the pool can rename unnamed stations, never a named one; an empty pool falls back to "Outpost" and "Station". Built in: `stars`, `greek_letters` |
| `void_reclaimer:tribute/village`, `tribute/trusted` | Loot tables | What a village gives: the first once a share, the second once a tribute when trust is high |
| `VillageTributeEvent` | Event (`api.event`, cancellable) | A tribute is ready: change its items, or stop it |
| `#void_reclaimer:spire/slurry_feed` | Item tag | What a Basin turns into Bio-Nutrient Slurry with purified water |
| `VillagerArrivedEvent` | Event (`api.event`) | When a survivor comes to a village, to dress them or give them a trade |
| `VillageHouseBuiltEvent` | Event (`api.event`) | Each time villagers finish a house, a repair included |
| `void_reclaimer:monolith_shape` | Synced datapack registry (`api.monolith.MonolithShape`) | `block`, `layers` (each `height`, `half`), `open` (cells left empty). Replace `void_reclaimer:monolith` or `void_reclaimer:pylon` to change what a Data Monolith or a Shield Pylon is raised from. An unknown `block` reads as Monolith Stone. Like any datapack registry, a change needs a world restart, not `/reload` |
| `MonolithRaisedEvent` | Event (`api.event`) | Once, when a Monolith's shape is full and it starts to call villagers |
| `#void_reclaimer:prospected` | Block tag | What an Ore Prospector marks: `asteroid_ores` and `rich_rock`, and any block a pack adds |
| `#void_reclaimer:asteroid_ores`, `#void_reclaimer:rich_rock` | Block tags | Rock only a tool with `ToolModuleType.takesOreWhole` drops, and rock that gives `asteroids.richRockDust` times the dust |
| `void_reclaimer:asteroid_vein` | Datapack registry, server only (`api.asteroid.AsteroidVein`) | `block`, `kinds` (dust kinds, none means all), `min_radius`, `share`, `width`, `depth` (0 shows on the surface). New chunks only |
| `void_reclaimer:milestone_criterion_type` | Code registry of `MapCodec<? extends MilestoneCriterion>` | Built-in: `always`, `dust_collected` (with no `kind`, all kinds together, or any one kind with `of_one_kind: true`), `dust_kinds_held` (both count dust *gathered* from clouds and drilling, `MilestoneContext.collected`, not the reserve), `blocks_placed`, `dust_full`, `dyson_tier`, `items_made` (a list of item ids the player must have held), `milestone_reached` (another milestone first, from `MilestoneContext.reached`, which counts one reached earlier in the same check, as milestones are checked in order) and `all_of` (a list of criteria, all at once). Code that reads what a milestone asks for (items to track, blocks to count) looks inside `all_of` with `MilestoneCriteria.parts`. Keep `log_decoded` and `taught` at the top of a milestone, not inside `all_of`: the Monolith and the wreck loot look for them there, so a nested one is never decoded or found. `of_one_kind` counts only when no `kind` is given. The Objectives panel shows the built-in types' progress with numbers; another type shows "Keep going" and a bar of done or not. A bare `type` is ours: `"dust_collected"` reads as `void_reclaimer:dust_collected` (`ModCodecs.byName`; `ExtensionGameTests.aBareCriterionTypeIsOurs`) |
| `void_reclaimer:replicator_category` | Synced datapack registry (`api.replicator.ReplicatorCategory`) | Replicator tabs; `order`, `title` |
| `void_reclaimer:casing` | Synced datapack registry (`api.body.Casing`) | `order`, `name`, `texture`, `requires` (milestone) |
| `void_reclaimer:trail` | Synced datapack registry (`api.body.Trail`) | `color` (none = accent), `particles`, `order`, `name`, `requires` |
| `void_reclaimer:replicator` recipes | Recipe type | `result` or `results` (kits), optional `title`, `description` and `inputs` (a list of `ingredient` and `count`, which defaults to 1, by item or tag: taken with the dust from the main inventory, then the offhand, then armor, and given back on a cancel); `cost` is a map of dust kind id → amount; `category` and `milestone` are registry ids |
| `void_reclaimer:size_class` | Synced datapack registry (`api.body.SizeClass`) | `scale` (`generic.scale`), `rank` (for module `min_size`), `name`, `storage_factor` (what the same storage pods hold on this size, 1 by default), `stays_in_orbit` (too big for a portal down to Earth, false by default), `speed_factor` (times the best thruster's top speed), `max_speed` (blocks a second, default 40) |
| `void_reclaimer:chassis` | Synced datapack registry (`api.body.Chassis`) | Body layout: `size_class`, `core_socket`, `sockets` (`id`, `accepts` socket types, `required`, `parent`, `pivot`, `area`, optional `mirror`: draw the section flipped left to right, for the far side of a pair built from one lopsided model; optional `boxes`: a list of `at` and `size`, a big body's small boxes, in blocks at scale 1, `at` being right, up, forward from the feet and `size` width, height, length); socket id = GeckoLib bone (5b); optional `cockpit` (`forward`, `up`, `right` in blocks at scale 1): first-person camera offset, and the hand is hidden; optional `basic_body` (`Chassis.BasicBody`): what a Remote Shell of it unfolds into, `sections` (socket id → item stack, `id` and `components`; the core socket's must name this chassis) and `core` (a core module stack, Mk I if none), with Mk I thrusters and storage pods on the mounts. A chassis a datapack adds needs it for its shells to unfold |
| `void_reclaimer:section` | Data component (`api.body.SectionStats`) | On section items: `socket_type`, tier, stats, `mounts`; core sections name a `chassis` |
| `void_reclaimer:module` | Data component (`api.body.ModuleStats`) | On module items: `kind` (fixed `ModuleKind`), tier, mass, `min_size`, core/thruster/storage specs (a thruster's `side_brake` adds to the dampener on drift off the nose, and `side_thrust` to the side and vertical keys). A core's `dyson_solar` adds that share of its `solar_rate` for each Dyson tier |
| `void_reclaimer:tanks` | Data component (a list of fluid stacks) | On a machine's item: what its tanks held, in the machine's own order (the Electrolyzer: water, oxygen, hydrogen), copied from the block entity by its loot table and poured back when it is placed. Any item with it shows a tooltip line per fluid it holds ("700 mB Water", `machine/TankLines`) |
| `void_reclaimer:light_pattern` | Data component (`api.body.LightPattern`) | On a cosmetic module: `name`, `steps` (brightness 0 to 1, looping) and `step_seconds` set the body's accent glow blinking. Running Lights have it as a default, and any fitted module with it does the same |
| `void_reclaimer:module` `collector` spec | Part of the module data component (`api.body.ModuleStats.Collector`) | On module items: `yield` (items per dust gathered), `energy_per_second`, `outputs` (dust kind id → item id). Run by `dust.Collectors` from `DustTicker` |
| `void_reclaimer:module` `plating` spec | Part of the module data component (`api.body.ModuleStats.Plating`) | On module items: `health` adds to the body's health and fades with the wear of the section holding it |
| `void_reclaimer:modules/signal_mapper` | Item tag | Sensors that show coverage on a map on the HUD |
| `void_reclaimer:modules/wreck_finder` | Item tag | Sensors that mark a player's wrecks and shells on the HUD |
| `void_reclaimer:relic` | Datapack registry (`api.relic.RelicDesign`, server only) | A kind of wreck: its kind of logs, weight, distance from spawn, damage, loot, palette and shape. A shape is `built` from a `relic_shape`, or a `template` from `data/<ns>/structure/`, an ordinary `.nbt` from a Structure Block, which needs no palette |
| `void_reclaimer:salvage_value` | Data map on items (`DustCost`) | What something no recipe makes breaks down into |
| `api.relic.SalvagedWhole` | Interface on a block | What the Salvage Tool takes out of it whole |
| `void_reclaimer:relic_shape` | Registry (`api.relic.RelicShape`) | A way of building a wreck from hull parts; a design's palette says what each part is made of |
| `void_reclaimer:modules/minds_eye` | Item tag | Sensors that act as a Mind's Eye: twice a Prospector's range and free wreck marks, for a constant drain |
| `void_reclaimer:modules/seed_vault` | Item tag | Utility modules that make Spires near them work twice as fast |
| `HandUsable` | Interface (`api.body`), on an entity | A right-click with an empty hand reaches this entity, not the active tool |
| `ToolModuleType.wear` | Interface method | How much each use wears a tool's section |
| `ToolModuleType.takes` | Interface method | Which artifact stats mean anything on a tool, so a trait never rolls where it does nothing |
| `void_reclaimer:modules/relic_scanner` | Item tag | Sensors that ping far wrecks |
| `void_reclaimer:modules/ore_prospector` | Item tag | Sensors that mark the nearest block of each ore |
| `void_reclaimer:uplink_modules` | Item tag | Modules that give a body a seat of its own |
| `#void_reclaimer:body_blueprints` | Item tag | Items that hold a body's design: Save, Apply and Queue missing on the Body tab act on the first one in the inventory (`Blueprints.isBlueprint`). Body Blueprint by default |
| `#void_reclaimer:nanite_fill` | Item tag | Blocks the Nanite Swarm builds with from the inventory when the offhand holds no block: Scaffold by default; only block items count |
| `ShipSpeedLimitEvent` | Event (`api.event`) | One ship's speed limit, asked when the ship layer first needs it and then once a second (`ship/motion/ShipSpeedLimit`, `ASK_TICKS`): config `ships.speedLimit` by default; `setLimit` gives that ship its own, a racer's or a hauler's (at least 0). With the sweep of fast ships off, never above what Sable's steps keep safe (`ShipSpeedLimitGameTests.anAddonCanGiveAShipItsOwnLimit`; the test listener acts only on ships named `vr_test_limit_50` and `vr_test_limit_300`) |
| `ShipPushedEvent` | NeoForge event, cancellable | A big body is about to push a ship it ran into; cancel and the ship stays as it was |
| `BodySeparationEvent` (`Apart`, `Together`) | NeoForge event, cancellable | A body coming apart or going back together; cancel and nothing changes |
| `half_of` on a chassis | Datapack field | Marks a chassis as the part that can fly apart from the body named: its core socket is that part's root, and the art is that body's rig |
| `void_reclaimer:bio_engine_fuel` | Data map on fluids (`api.ship.ThrusterFuel`) | What a Bio Engine burns: `thrust` and `burn`, as `thruster_fuel` is for a Chemical Thruster |
| `void_reclaimer:module` `afterburner` spec | Part of the module data component (`api.body.ModuleStats.Afterburner`) | On module items: `speed_factor`, `burn_seconds`, `cooldown_seconds`, `energy_per_second`. The strongest on a body counts. Run by `flight.Afterburners` |
| `void_reclaimer:module` `lander` spec | Part of the module data component (`api.body.ModuleStats.Lander`) | On module items: `brake_height` and `touchdown_speed`. No fall damage, and a fall held down near the ground, with no power needed. The highest brake on a body counts. Run by `flight.Landers` |
| `void_reclaimer:module` `deflector` spec | Part of the module data component (`api.body.ModuleStats.Deflector`) | On module items: `energy_per_rock`. Stops debris rocks while there is energy to pay; the cheapest on a body counts. Run by `weather.Deflectors` |
| `void_reclaimer:module` `air_filter` spec | Part of the module data component (`api.body.ModuleStats.AirFilter`) | On module items: `weather` (the kinds it stops) and `seconds_per_item`. Burns `#void_reclaimer:air_filters` from the inventory while exposed. Run by `weather.AirFilters` on `SpaceWeatherEvent.Exposed` |
| `void_reclaimer:tool_module_type` | Code registry (`api.body.ToolModuleType`) | What a tool module does (`use`, `breakSpeed`, `takesOreWhole`); items name one with the `void_reclaimer:tool_module` component |
| `void_reclaimer:holo_readout` | Code registry (`api.holo.HoloReadout`) | A readout a Holo Projector can show: a sampler (world to snapshot, server side) and a pure formatter. The lang key `holo_readout.<namespace>.<path>` names it; lines past 8 or 48 characters are cut |
| `void_reclaimer:holo_projector` | Create registry entry (`create:display_target`) | `compat.create.HoloDisplayTarget`: a Display Link writes to a Holo Projector |
| CogScript `holo` module | Mixin into Advanced Electricity's `ComputerOS` (`compat.act.HoloScript`) | Programs write to Holo Projectors: `docs/ADVANCED_COMPUTER_TECHNIC_PATCH.md` |
| `void_reclaimer:tool_module_type` built-ins `drill`, `harvester` | Code registry entries | Mechanical Drill and Matter Harvester: `breakSpeed` on `#void_reclaimer:asteroid_blocks`; the break rules are in `asteroid.Drilling` |
| `HelperChargeEvent` | Event, mutable charge | About once a second for each Helper Drone: `charge` per tick starts as what sunlight, a Station Core and a Charging Pad in range give; an addon raises it to add another way to charge a drone |
| `CollectorPowerEvent` | Event, mutable power | About once a second for each Cloud Siphon: `power` starts as the shaft's (1.0 at 64 RPM, 0 below the minimum speed); an addon (electricity) raises it to run the block without rotation |
| `void_reclaimer:fabricating` recipes | Recipe type (`fabricator.FabricatingRecipe`) | The Fabricator's own recipes: `result` or `results`, `inputs` (a list of `ingredient` and `count`, taken from the main inventory, then the offhand), `cost` (dust, from the body), `energy` (body energy, default 5), `ticks` (default 100), optional `milestone`. Paid when queued; a cancel gives the items and the dust back. A result in `#void_reclaimer:not_fabricated` is kept out. Never matched by a crafting grid |
| `void_reclaimer:freezing` recipes | Recipe type (`machine.FreezingRecipe`) | `ingredient`, `results`; run by the Encased Fan type below |
| `void_reclaimer:freezing` fan type | Create registry entry (`create:fan_processing_type`) | `machine.FreezingFanType`, priority 450, active in powder snow; registered through `MachineSetup.FAN_TYPES` |
| Spout behaviors | Create `BlockSpoutingBehaviour.BY_BLOCK` | `machine.SpoutCasting` on the Depot; add more casting by registering for another block |
| `void_reclaimer:config` recipe condition | NeoForge condition (`machine.ConfigCondition`) | `key` names a toggle in `Config.TOGGLES`; gates any recipe on a config switch |
| `void_reclaimer:thruster_fuel` | Data map on fluids (`api.ship.ThrusterFuel`: `thrust` multiplier, `burn` mB per tick at full throttle) | What a fluid is worth in a Chemical Thruster; only listed fluids enter its tank. `data/<ns>/data_maps/fluid/thruster_fuel.json` |
| `void_reclaimer:asteroids` | Chunk generator type (`asteroid.AsteroidChunkGenerator`) | A flat-generator subclass; a dimension can use it with the flat `settings` object |
| `#void_reclaimer:asteroid_blocks` | Block tag | Blocks only the drill and harvester can break |
| `#void_reclaimer:modules/trim` | Item tag | Modules a chassis with `"trim": false` refuses at install |
| `#void_reclaimer:modules/dust_sensor` | Item tag | Items that work as a Dust Sensor in a sensor slot |
| `#void_reclaimer:modules/storm_scanner` | Item tag | Items that work as a Storm Scanner in a sensor slot |
| `void_reclaimer:module` `stabiliser` spec | Part of the module data component (`api.body.ModuleStats.Stabiliser`) | On module items: `turn_rate` adds to the body's turn rate, and fades with the wear of the section holding it |
| `void_reclaimer:module` `ion_shield` spec | Part of the module data component (`api.body.ModuleStats.IonShield`) | On module items: `share` (0 to 1) is how much of an ion storm's signal loss it keeps off a link to the body it is on; the best one on a working section counts |
| `#void_reclaimer:ion_shield_upgrades` | Item tag | What a Relay or an Uplink Seat takes as an Ion Shield Upgrade; the block keeps the item and drops it |
| `#void_reclaimer:air_filters` | Item tag | What a Toxic Air Filter burns |
| `#void_reclaimer:salvageable` | Block tag | Blocks the Salvage Tool refunds |
| `DustGainEvent` | Event, modifiable + cancellable | Before cloud dust is added |
| `MilestoneReachedEvent` | Event | After a milestone is reached in play |
| `ReplicatorJobFinishedEvent` | Event, mutable outputs | Before a finished job's items are delivered |
| `FabricatorJobQueuedEvent` | Event, cancellable, mutable results | When a player queues a Fabricator job, every check passed and nothing paid yet: cancel to take nothing; change what it makes (it must fit the nine output slots) |
| `FabricatorJobFinishedEvent` | Event | When a Fabricator job puts what it made into the output; read-only, with the job's owner (who may be offline) |
| `BodyStatsEvent` | Event, replace stats | When body stats are computed (cached until the body changes), both sides |
| `BodyChangedEvent` | Event | After a body changed (sections, modules, looks), server side |
| `ModuleUseEvent` | Event, cancellable | Before the active tool module is used |
| `MassDriverLaunchEvent` | Event, cancellable, mutable counts | When a Mass Driver fires a payload, before the Dyson counters change; counts start from the payload's tag |
| `void_reclaimer:config_choice` | Recipe condition (`machine.ConfigChoiceCondition`) | `key`, `value`: the recipe loads only at that setting of a config choice (`shellPrices`) |
| `BodyCrashEvent` | Event | A body flew into something, on the server, before any harm. Cancel it, change the damage, or say whether blocks break |
| `void_reclaimer:crash_proof` | Block tag | Blocks no crash breaks |
| `void_reclaimer:space_weather` | Synced datapack registry | A kind of bad weather: where, how often, how long, what shelters a body and what it does |
| `void_reclaimer:weather_exposure_type` | Code registry | What shelters a body: `everywhere`, `open_sky`, `sun_line` built in |
| `void_reclaimer:weather_effect_type` | Code registry | What weather does each second: `wear`, `damage`, `energy`, `rocks` built in |
| `SpaceWeatherEvent` | Event | `Warning` (cancellable), `Started`, `Ended`, and `Exposed` (cancellable, with a share a part can reduce) |
| `ShipCrashEvent` | Event | A ship's hit is about to break a block, on the server, once for each block. Cancel it to keep the block |
| `ShipRestedEvent` | Event (`api.event`) | A ship that was moving is now exactly still and the ship layer is not setting it going again (`ship/motion/ShipKeeper`): Sable put it to sleep after it slowed or was let rest, or something stopped it dead. Once each time, with its speeds the step before. Told only (`ShipKeeperGameTests.aShipLetRestIsToldItCameToRest`, `aShipKeptMovingNeverComesToRest`; the test listener records ships named `vr_test_let_rest` and `vr_test_watch_rest`) |
| `RockFractureEvent` | Event | Too much drilling is about to split a rock, with the blocks that would come away. Cancel it to keep them |
| `MainBodyWreckedEvent` | Event | A main body was destroyed and left as a wreck, with the wreck's id. The player already wears a new starter body |
| `BodyCollisionEvent` | Event | A body hit something in flight: a big body by its hit boxes, or a smaller one against a big body. One crash is one event, with the speed it had, the speed it kept and the part lost. Fires on the client that flies the body |
| `ShellLinkEvent.Pre` | Event, cancellable | Before a link changes anything; cancelled, the link ends `CANCELLED`. A listener that throws counts as a refusal |
| `ShellLinkEvent.Started`, `.Ended` | Event | After a link is made, or ended with its `Reason`, and saved. An end cannot be stopped |
| `PlanetRestoredEvent` | Event | Once, when the last sector of ruined Earth is restored, right after its `SectorRestoredEvent`. The debug command that sets the map does not fire it (`api.event`) |
| `SectorRestoredEvent` | Event | After a sector of ruined Earth first counts as restored, with its number and the new count |
| `void_reclaimer:planet_sectors` | Data component (Integer) | One bit per restored sector; any item carrying it is kept up to date only by `PlanetaryGridItem`, and the map layer shows it in either hand |
| `#void_reclaimer:dyson/satellite_payloads` | Item tag | Items the Mass Driver launches as one Dyson Swarm Satellite each |
| `#void_reclaimer:dyson/truss_payloads` | Item tag | Items the Mass Driver launches as one Dyson Shell Truss Module each |
| `#void_reclaimer:portal_frame` | Block tag | Blocks that may form an Atmospheric Portal's frame, light with a Portal Igniter and hold its panes (the Portal Frame by default; `PortalGameTests.anyBlockInThePortalFrameTagMakesAFrame`) |
| `#void_reclaimer:launch_frame` | Block tag | Blocks that may form the Launch Complex's ring (Scaffold, Portal Frame, Create's industrial iron block and andesite casing) |
| `#void_reclaimer:spire_frame` | Block tag | Blocks that may form a Spire tower's frame; by default it includes `#void_reclaimer:launch_frame` |
| `#void_reclaimer:pylon_drivers` | Block tag | Rotation sources that charge a Shield Pylon when they drive its network: the Quantum Receiver. Another source turns a pylon and charges nothing |
| `#void_reclaimer:spire/catalysts` | Item tag | What a Spire tower burns per pulse |
| `#void_reclaimer:spire/water`, `#void_reclaimer:spire/slurry` | Fluid tags | What fills a Spire tower's two tanks |

## Fixed sets (enums by design)

An enum is allowed only for a set listed here (`CLAUDE.md`, "Extensibility", rule 2). Moved from `CLAUDE.md` on 2026-11-06.
- `HostRole` (`link`): what a `BodyHost` is for (shell, wreck, mirror). Each is a rule of remote control, not content; an unknown saved role reads as a shell, so a body is never lost.
- `ShellOrder` (`link`): what a shell nobody is in does (hold, follow, come back). Each is a rule of remote control, not content; an unknown saved order reads as a hold.
- `GravityMode` (`space`): what a Gravity Generator's field pulls toward (itself, or the face it stands on). Each is a rule of the field's math, not content; an unknown saved mode reads as a plane.
- `ShellLinkEvent.Reason` (`api.event`): why a link ended (left, signal lost, body lost). Each is a rule of remote control, not content.
- `ShellPrices` (`link`): the settings of the `link.shellPrices` config choice. Each is a preset of recipes, and new prices come from datapack recipes.
- `RelicScanner.Size` (`relic`): what a Relic Scanner tells apart, read from a design's length. Each is a word on the HUD, not content.
- `Archives.State` (`relic`): what a Monolith's archive slot is doing, for its screen. Each is a line of text, not content.
- `ArtifactStat` (`api.relic`): what an artifact's traits can change. Each needs its own rule where the game reads it; new traits come from datapacks.
- `ModuleKind` (`api.body`): the mount kinds sections offer (core, thruster, storage, sensor, tool, cosmetic, utility). Each has its own rule in `BodyStats`; new behaviour comes from new modules of these kinds (tools: `ToolModuleType`). Sections themselves are open (socket types are free ids).
- Outcomes of one action, for its message and CC (`StationAssembly.Result`, `SpireAssembly.Result`, `LaunchComplex.Result`, `DockingClampBlockEntity.Status`, `Nanites.Result`, `GhostPrint.Result`, `SensorPulse.Result`, `FabricatorRules.Result`, `Links.Result`, `BuildQueue.Result`, `ShellRecovery.Result`, `BodyRules.Check`, `ReplicatorLogic.QueueResult`, `SpireBlockEntity.Start`): each is a rule of that action, not content. Added 2026-11-06, when the review found them unlisted; a new outcome goes in the same PR as its rule.
- What a screen's button asks the server to do (`BodyActionPayload.Action`, `FabricatorActionPayload.Action`, `ReplicatorActionPayload.Action`, `ToggleFlightSettingPayload.Setting`): each is a request the server handles with its own rule, and a new one needs new code on both sides.
- A helper drone job's steps (`Collecting.Phase` and `.Action`, `Ferry.Phase` and `.Action`, `Mining.Phase` and `.Action`, in `helper`): each is a state of that job's own steering, not content; new kinds of work are new jobs.
- `SensorPulse.Strength` (`dust`): how near a Dust Sensor's pulse found a cloud, a word on the HUD. `AsteroidBody.Size` (`asteroid`): the three size classes the field generator places, each with its own numbers in `AsteroidField`; new rock comes from asteroid kinds, which are data.
- `SkyEra` (`earth`): the three looks of ruined Earth's sky (ruined, healing, restored), set by how much is restored. Saved by name.
- `HoloDisplay.Mode` (`display`): what a Holo Projector shows (text, readout, model, body, globe, ship, map). Each needs its own renderer. Saved by name, so new modes keep old saves readable. Listed as fixed unattended on 2026-11-06; whether addons should add modes through a registry is a decision pending for the owner.
- Jade providers (`VoidReclaimerJadePlugin.MachineLines`, `.HiddenFinds`, in `compat.jade`): single-instance enums, the usual Java singleton, not sets.

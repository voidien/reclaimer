# Package and folder structure

Base package `com.voidreclaimer`. Packages are created only when a phase needs them (no empty stubs).

```
src/main/java/com/voidreclaimer/
├── VoidReclaimer.java            @Mod entry; wires registries to the mod bus
├── VoidReclaimerClient.java      @Mod(dist = CLIENT) entry; client-only setup
├── Config.java                   ModConfigSpec, the common config (game rules and numbers)
├── ConfigStale.java              a log warning for a config value a file kept from an old default; a changed default adds its old value here
├── ClientConfig.java             ModConfigSpec, the client config (motion effects, sounds); registered from VoidReclaimerClient
├── registry/                     DeferredRegisters: ModBlocks, ModItems, ModBlockEntities,
│                                 ModEntities, ModAttachments, ModDataComponents, ModMenus,
│                                 ModRecipeTypes, ModRecipeSerializers, ModCreativeTabs; DescribedItem (a plain item that
│                                 shows its item.void_reclaimer.<name>.tooltip line: the materials, and the one helper
│                                 the parts, modules and Scrap use too); BlockItemTooltips (the same line for a block item,
│                                 block.void_reclaimer.<name>.tooltip, from the hover event: a block item has the block's key)
├── network/                      CustomPacketPayload records + ModPayloads registrar; PlayerCache (what a sender last told each player, forgotten at logout and server stop)
├── space/                        Phase 1: dimension keys, spawn/respawn, dimension lock, zero-G, void boundary
│   └── hold/                     bodies held in a ship's frame (the hybrid on Sable): the sweep in the ship's coordinates, holds
├── energy/                       Phase 1: per-player energy (replaces hunger), sunlight charging
├── command/                      /void_reclaimer debug commands
├── debug/                        debug tools: readouts, overlays, test scenes, Ponder structures (PonderStructures)
│   └── showcase/                 the showcase world: exhibits, the build queue, labels, the tour
├── mixin/                        Mixins (only where no NeoForge event exists); config: void_reclaimer.mixins.json; patches of other mods that may change, void_reclaimer.compat.mixins.json (not required)
├── flight/                       Phase 2: ThrusterFlight physics (shared), stats, input, settings, server checks
├── dust/                         Phase 3: DustNoise sampler, cloud queries, accumulation
├── discovery/                    deep-space discoveries (docs/design/world-and-dust.md, "Exploration"): the clock and types
│   ├── comet/                    comets: the pass (CometPath), the head and the tail
│   └── shower/                   rock showers: the plan (ShowerPlan) and the type
├── replicator/                   Phase 4: recipe type, DustCost, milestones, queue logic, ReplicatorData
├── salvage/                      Phase 4: Salvage Tool and dust refunds
├── recycler/                     the Recycler: its block, why it waits (RecyclerWork, pure), what it gives for an item (RecycleRules, pure), what counts as holding something, the search for recipe loops that pay
├── nanite/                       Phase 4: Nanite Swarm (build in empty space)
├── tether/                       Phase 4: Tether Anchor leash and recall
├── core/                         Phase 4: Backup Cores, respawn choice, death marker
├── weather/                      Space weather: the clock, the runner, the built-in exposures and effects
├── blueprint/                    Blueprints: a ship or station saved as a Create schematic (later: printing one)
├── blockwear/                    Block wear (build order step 7): BlockWear (the one call, its event, crashes), BlockWeather (debris and Earth's weather), WearingBlock, WearingSlab, WearingStairs, WearingTransparent, WearingPane, WearingPillar
├── blackhole/                    Black holes: the built-in kinds, where they lie (pure), what a level keeps of each (later: their pull, the Matter Extractor)
├── hint/                         One-time hint cards: the built-in conditions and hints
├── codex/                        The Codex's pages: the built-in ones and which a player has
├── api/                          public API: registry keys, registry element types, extension interfaces, events
│                                 (event/ for every event; one subpackage per area: asteroid, blackhole, body, codex,
│                                 component, control, display, dust, gravity, holo, hint, link, milestone, monolith, relic, replicator, ship,
│                                 station, terraform, weather)
├── body/                         Phase 5: BodyData attachment (sections per socket, modules per mount), BodyView,
│   │                             BodyStatsMath (the api's BodyStats added up), BodyRules, BasicSections, BuiltinBodies, Bodies (server),
│   │                             ToolModules, Modules, InventoryLock, Cosmetics
│   ├── part/                     SectionItem, ModuleItem
│   ├── lifter/                   the Lifter pack: what it lifts, the block it carries, and the order a move is written in
│   ├── runner/                   the Runner pack: its trip, filters, home, screen menu, and the hand-over at the storage
│   └── assembly/                 (5b) 3D assembly view logic
├── display/                      Holo Projector: HoloDisplay, block and block entity, Readouts, ReadoutKinds
├── asteroid/                     Phase 6: AsteroidField/AsteroidBody (pure), AsteroidChunkGenerator, AsteroidBlock, Drilling
├── machine/                      Phase 7: machine blocks, block entities, menus, transport
├── dyson/                        the Dyson Sphere: tiers, the saved satellites and trusses (DysonSphereData), launches
├── launch/                       the Launch Complex: the pad (LaunchPad, pure), the Launch Controller, the launch animation
├── fabricator/                   the Fabricator: crafting recipes from the body's items and energy, a timed queue, its output
├── hull/                         ship and station blocks: HullGrade (the plating grades and their numbers)
│   └── air/                      room air: the Air Vent, its share of the room's gas (AirShares, pure), the two gases (RoomGas)
├── shipcam/                      ship cameras: the Hull Camera, its id (CameraIds) and range (CameraRules); later the Video Screen and Feed Card
├── station/                      Phase 8: multiblock validation & controllers
├── helper/                       Phase 8: helper drone entity, steering, task logic
├── earth/                        Phase 9: ruined_earth keys, Atmospheric Portal
├── terraform/                    Phase 10: Terraformer blocks, biome rewrite + chunk resend
├── shield/                       the Climate Shield's pylons (the Shield itself is earth/ClimateShield)
├── railgun/                      the Cargo Railgun: its two ends and the Sensor Card that links them
├── probe/                        the Probe Launcher: firing Remote Shells and Relays to far places
├── relic/                        derelict relics: the wrecks, what's in them, and the archive's decoding (docs/design/relics.md)
├── monolith/                     the Data Monolith: one to a healed sector, villagers, trust, tributes, the archive
├── client/                       client-only (never referenced from common code)
│   ├── input/                    keybinds, thrust input sampling
│   ├── hud/                      dust meter, Dust Sensor overlay
│   ├── screen/                   replicator, assembly, machine screens
│   ├── hold/                     bodies held in a ship's frame as the client has them: their state from the server, drawn turned
│   ├── camera/                   first-person cockpit, the orbit camera, photo mode and its debug tools
│   ├── sound/                    flight and thruster sounds
│   ├── ponder/                   the Ponder plugin and its scenes (docs/ponder-catalog.md)
│   ├── debug/                    client debug tools: the GUI readout, particle census, command files
│   └── render/                   GeckoLib body/part/drone renderers, player model replacement
│       ├── body/                 the body renderer, its looks and poses, bone probes
│       ├── holo/                 the Holo Projector's renderers
│       └── ar/                   what a HUD Link Mk II's programs draw in the world: ArClientScenes (the client's mirror)
├── link/                         remote control: BodyHost (a body nobody is in), HostRole
├── marks/                        the player's HUD marks: HudMarks (the Control Panel's "show on HUD" pins; Info/GPS's points later)
│   ├── ar/                       the HUD Link Mk II's shapes in the world (ui.md, "HUD Link Mk II and AR"): ArShape, ArGroup, ArScene (one computer's, with its limits), ArLimits; the `world` display's server side WorldDisplay (its `display_target`), ProgramAr (reach, lifetime, sending), ArEdits, ArTables (Lua tables in) and ArMirror (the client's copy)
│   └── display/                  the display scene API every display shares (ui.md, "Display scene API"): DisplayTargets (the `display_target` registry, finding what a computer reaches), Displays (the shared words and rules), DisplayChange (what is sent)
├── control/                      the Control Panel's server side: Grids (which grid a player is on), GridCensus and GridRows (its rows), ControlReach (the gates every write from afar passes), BlockNames (every rename and name read, any block entity)
├── ship/                         7b: block ship thrusters (Sable actors), ThrusterMath, the Helm (seat, PilotInput, ThrustAllocator, Ships)
│   ├── balance/                  the Mk II balance view's server side (ui.md, "The balance view"): ShipBalance (centre of mass, each thruster's miss), ShipBalances (the read), BalanceSync (who is sent it)
│   ├── jump/                     the jump drive (ships-and-stations.md, "The jump drive"): JumpMath (range, cost), JumpPlaces and JumpMarks (a player's places, "Mark here")
│   ├── identity/                 vessels' numbers, names and logs (ships-and-stations.md, "Ship identity"): VesselRegister (pure), ShipRegistry (the server's, saved with the overworld), VesselNames
│   └── motion/                   the ship layer on Sable's public API: each ship's exact motion (ShipHistory), and the fixes built on it
├── compat/jei/                   @JeiPlugin + categories (only loaded when JEI present)
├── compat/cc/                    CC: Tweaked generic peripherals (only loaded when CC present); most inherit their functions from compat/functions
├── compat/functions/             the functions a script can call on our blocks, for any computer mod (names nothing of CC but @LuaFunction)
├── compat/create/                Create hooks that are not machines: the Holo Projector as a Display Link target
├── compat/createaddition/        Create Crafts & Additions hooks that are not machines: its wires as a Control Panel grid join
├── compat/act/                   the `holo` module for CogScript (docs/ADVANCED_COMPUTER_TECHNIC_PATCH.md)
├── compat/jade/                  Jade tooltips: machine lines, a worn block's condition, hidden finds (only loaded when Jade present)
├── compat/hypertube/             Create: Hypertubes, soft: its trip flag read by name, so a body on a trip is carried (api CarriedEntities)
├── compat/crash/                 other mods that break ship blocks in a crash (Sable: Destructive): a warning at start and to operators, nothing turned off
├── gametest/                     GameTests (./gradlew runGameTestServer) + TestPlayers helper
│   └── <area>/                   one folder per Mission section (tools/mission/sections.json ids: cc, ships, world, held, body, ...) plus debug/; *Bench in perf/; the root keeps only the harness (GameTestPlacementTest)
└── datagen/                      GatherDataEvent providers (recipes, loot, tags, lang, models)

src/main/resources/
├── data/void_reclaimer/dimension/          deep_space.json, ruined_earth.json
├── data/void_reclaimer/dimension_type/     dimension types
├── data/void_reclaimer/worldgen/           noise settings / biomes / features
└── assets/void_reclaimer/
    ├── geo/  animations/                   GeckoLib models & animations
    └── textures/                           textures
src/main/templates/META-INF/neoforge.mods.toml
src/generated/resources/                    datagen output (committed)
```


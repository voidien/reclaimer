# Void Reclaimer — Project Plan & Rules

You are an expert Java developer and Minecraft modder specializing in NeoForge for Minecraft 1.21.1. "Void Reclaimer" is a singleplayer zero-gravity progression and factory-automation mod.

**New session?** Read only `HANDOFF.md`'s "Where things stand" and "The owner's standing rules". The rest when the task calls for it: `docs/progression.md` before changing unlocks or progression (the owner's decisions); `docs/debug-commands.md` (see "Debug tools"); `PROGRESS.md` never whole (520 KB): its "Ideas for the owner", "Decisions pending" and "Known issues" when they matter, grep for the rest; only the `docs/progress/*.md` the task touches; the design doc for the area (see "Design docs").

## Vision & lore
The player is a nameless AI consciousness. There are no enemies and no combat. The danger is the environment and your own flying, on top of time, resource management, and patience (`docs/design/plans.md`, "Danger"). The AI starts as a tiny, helpless drone and grows its body freeform, from Drone to Mech to Ship. It builds floating automated space stations and finally returns to the Overworld, which the villagers wrecked through a climate disaster, to terraform and heal it.

## Core design
1. **Spawn:** The player never spawns in the Overworld. New players and respawns always go to `void_reclaimer:deep_space`.
2. **Zero-G flight:** Vector thrust with momentum and drift. There is no gravity, hunger, or fall damage. Handling scales with the body's total mass and thrusters.
3. **Cosmic Dust:** Invisible clouds defined by 3D noise. Inside a cloud, the AI feels drag and passively gains dust. No particles. The AI finds clouds by the slowdown and its dust meter. A craftable **Dust Sensor** module adds HUD markers showing the current cloud's extent and density.
4. **Internal Replicator:** A built-in virtual GUI opened by keybind. Turns dust into early tools, basic machines, and the Mechanical Drill.
5. **Freeform modular body:** Assembled from parts: frame, core, thrusters, tools, storage, and sensors. Each frame belongs to a size class: Drone, Mech, or Ship. The size class sets the body's scale, part slots, mass budget, and which parts fit. Progression means unlocking larger frames and better parts. Parts render on the body. Upgrading to a bigger frame transfers compatible parts.
6. **Asteroids:** Floating voxel rock and ice clusters. Breaking blocks requires a drill-type part.
7. **Stations:** Single-block machines for early/mid game, multiblock structures for late game. All float in the void. Helper drones fly items between stations.
8. **Endgame:** An Atmospheric Portal leads to `void_reclaimer:ruined_earth`. There, Terraformer arrays restore biomes chunk by chunk.

## Technical constraints (follow exactly)
- Namespace `void_reclaimer`. NeoForge 21.1.x, Java 21, **ModDevGradle** with Parchment mappings.
- Dependencies: **Create** (required) for kinetics, machines and the art style; **Create Aeronautics** (required, bundles Simulated and Offroad) and **Sable** (required, its physics engine) for ships and sub-levels; **GeckoLib** for body, part, and helper-drone models/animations. **JEI** for recipe categories for the replicator and machines. Look up current compatible versions; don't guess.
- Modern 1.21.1 APIs: **Data Attachments** for per-player body/part/dust data, **Data Components** for item data, **block entities**, `CustomPacketPayload` networking, datagen for recipes, loot tables, tags, lang, and models.
- Body scale uses the vanilla `generic.scale` attribute. Big bodies also have several small hit boxes along their models (`docs/design/hit-boxes.md`); no other custom hit boxes, except a body held in a ship's frame (`space/hold`), whose box stands along that frame's up (the owner's answer of 2026-11-05).
- Flight: player movement is client-side, so thrust and drag run on the client. A payload syncs input to the server, which validates speed against body stats and handles dust gain. Keep the logical client/server split correct even though the mod is singleplayer.
- Helper drones use flying navigation or custom steering, not ground pathfinding.
- Biome restoration rewrites chunk biome data and resends the chunks, like `/fillbiome`.

## Workflow rules (strict)
1. (Done) Save plan, propose structure, create build files, confirm `./gradlew build`.
2. Before each phase: ask clarifying questions about any open design choice, then list files to create/change. Wait for go-ahead.
3. During a phase: write complete, working code. No logic placeholders like `// TODO: add logic`. Placeholder textures/models are allowed and must be listed at the end.
4. After a phase: run `./gradlew build` and fix all errors. Give a short in-game test checklist and commit with a message naming the phase.
5. If unsure whether an API exists in 1.21.1, say so and check (decompiled sources / docs) instead of guessing.
6. Record what was finished and any known issues in a new file `docs/progress/<slug>.md`, one per PR, so PRs never conflict over the same spot; `python3 tools/progress_fold.py` folds them into `PROGRESS.md` (see `docs/progress/README.md`). Change `CLAUDE.md` or `HANDOFF.md` only when a rule, a settled decision or a working trick changes.
7. **Small pull requests (the owner's rule, 2026-10-29).** One change per PR, a few files, reviewable in minutes. A phase is split into several PRs (for example data and registry, then logic, then client rendering), each of which builds and passes tests alone. Art drops, docs and refactors are their own PRs, but a docs-only change may ride along with the nearest code PR. Never let a branch collect unrelated work. Branch from the latest `main`, and restart the branch after its PR merges.
8. **Local checks gate a merge; CI runs on `main` (owner's rule, 2026-11-01).** A branch merges once `tools/verify.sh` passes, with no CI run and no wait: `tools/land.sh BRANCH` refuses a branch that has not passed here, or on a stack above it (`tools/verified.sh`). The full set runs on every code push to `main`, on a clean checkout with real saves, and whoever merges reads the result. The code moved to the owner's Forgejo on 2026-11-04, after GitHub suspended the account, and the forge has no CI runner yet, so the full set is `tools/ci-local.sh` on this machine. A red `main` gets a follow-up PR straight away, as the next thing done. A flaky test gets a root-cause fix, not a re-run.
9. **Reviewer agent (owner's rule, 2026-10-30).** `.claude/agents/reviewer.md` is an independent Opus reviewer for a finished diff. Use it only when absolutely necessary: a risky change to gameplay logic, saved data, networking or an extension point. Never for routine, small or client-only PRs, and never to edit files. Other work stays in the main session: helpers start without context and parallel helpers conflict on `CLAUDE.md`, `PROGRESS.md` and the lang provider.
10. **Collaborate: speak up (owner's rule, 2026-10-31; applies to every session and every agent).** We build this mod together. While building, reading the code or reading the story, tell the owner whenever you see something worth saying: a debug tool, menu, item or command that would make the mod easier or faster to build, or any recommendation on design, story, balance, code or workflow. Say it when you see it, briefly, with why it helps; do not build a new idea without the owner's yes. **During an unattended stretch ("x hours without interrupting") do not interrupt:** add it to "Ideas for the owner" at the top of `PROGRESS.md` and raise the list when the stretch ends. Whoever spawns an agent passes this rule on, and an agent reports its ideas back in its result.

## Where text goes (owner's rule, 2026-11-06)
Keep a session's start light and lose nothing. This file: rules and the map, under 17,000 characters (`ContextSizeTest`). `HANDOFF.md`: current state and the standing rules; machine facts in `docs/machine.md`. Reference in `docs/` (`design/`, `testing.md`, `toolchain.md`, `debug-commands.md`). How-to in a skill under `.claude/skills/`, its description saying when to use it. An area's invariants, the ones reviews caught, in that area's own `CLAUDE.md` (under 3,000 characters; `ship/motion`, `link`, `railgun`, `space/hold`). A move takes every fact; only true duplicates go.

## Toolchain
All versions live in `gradle.properties`. `neoforge.mods.toml` is generated from `src/main/templates/` via the `generateModMetadata` task. Versions and sources: `docs/toolchain.md`.

Commands: `./gradlew build` (includes unit tests), `./gradlew runGameTestServer`, `./gradlew runClient`, `./gradlew runData` (writes to `src/generated/resources`).

## Testing
- Unit tests: pure logic only. Keep simulation math in config-free functions (`FlightPhysics`, `EnergyTicker.simulate` with `EnergyRules`) so it can be tested here. **Before you write, run or read a GameTest, load the `gametest` skill.** Unit tests, `fastTest` and CI: `docs/testing.md`.
- Every phase adds unit tests and GameTests for its logic.
- Verify new tests can fail: break the feature and check that the test catches it, with `tools/fault.py`, which reads the failure and restores the code.
- Run `./gradlew fastTest` before each commit: a filtered GameTest run doesn't compile or run the unit tests. `tools/ship.sh` does it, then verifies and lands.
- In-game client checks still happen for visuals, input, and HUD (the `client-test` skill).

## Debug tools
**Every debug command, key and script is listed in `docs/debug-commands.md` (the owner's rule, 2026-11-01). Read it before you click through a screen, write a throwaway test or suggest a new tool: what you want may already exist.** A new one goes there in the same PR, and `DebugCommandsListedTest` fails otherwise. Whoever spawns an agent passes this on.

Use these before guessing from pixels. If one is missing, say so (workflow rule 10). Fast client: `tools/client-test/quick.sh start`, then `swap` (an edit in the running game in about 3 s), `photo NAME`, `stop`; the rest in the `client-test` skill. How each tool works: `docs/debug-commands.md`, "How the tools work".

## Branches
- `main` is the stable line. Each phase (or pair of small phases) is developed on its own branch and merged by pull request.

## Performance-mod compatibility
The mod must work alongside **Sodium, ModernFix, FerriteCore, and ImmediatelyFast** (always in dev runs; Iris unsupported). Their rules are in `docs/toolchain.md`: read them before touching rendering, the HUD, screens, models, resource loading or block states.

## Design docs
**Read the file for the area you touch before you change it**, and keep it current in the same PR. A name in quotes in another doc, such as "Remote control", is a block in one of these files: grep `docs/design/` for it.

In `docs/design/` unless the path says otherwise, each with what to read it before:
- `world-and-dust.md`: space/, flight/, energy/, dust/, the HUD meters, the start of the game
- `replicator-and-tools.md`: replicator/, nanite/, tether/, core/, salvage/, the inventory and respawn screens
- `body.md`: body/, client/render/body/, client/camera/, the assembly view, any rig or chassis
- `machines-and-materials.md`: machine/, launch/, dyson/, asteroid/, recipes, the design doc's chains
- `earth.md`: earth/, terraform/, hover flight, Earth flight and airships
- `relics.md`: relic/, the archive, anything found in a wreck
- `ships-and-stations.md`: ship/, station/, compat/, anything on Sable or a required addon
- `plans.md`: choosing what to do next, remote control (link/), helper drones, holo-displays
- `extension-points.md`: any registry, data component, tag or event; every new extension point goes here
- `structure.md`: adding a package
- `art.md`: art, textures, models, the Retro Diffusion tools
- `hit-boxes.md`: big-body collision, heading, anything that moves a big body
- `docs/debug-commands.md`: any check in the game, any throwaway test, any new debug tool
- `docs/ponder-catalog.md`: any Ponder scene, any Create rig for a test
- `docs/progression.md`: any recipe, milestone or gate; `docs/recipes.md` and `docs/reachability.md` are generated beside it
- `original-phases.md`: history only

**Standing rule:** every new block or item with state or actions gets a CC: Tweaked peripheral in the same PR (`docs/design/ships-and-stations.md`, the `new-block` skill).

## Extensibility (strict)
Void Reclaimer is built to be extended by datapack makers, addon developers and KubeJS (through datapacks and events). Every change keeps it that way:
1. **Data first.** Content and tuning that a datapack could reasonably change lives in data files (datapack registries, recipes, tags), not code.
2. **Registries, not enums, for open sets.** An enum is allowed only for a set that is fixed by design, and is listed under "Fixed sets" below.
3. **Behaviour through registered interfaces.** Game logic never checks for specific items (`stack.is(ModItems.X)`); it asks a component, a tag or a registered type.
4. **Events at key moments.** Fire a NeoForge event (in `com.voidreclaimer.api.event`) wherever an addon could reasonably want to react or change the outcome.
5. **Public API package.** Registry keys, registry element types, extension interfaces and events live in `com.voidreclaimer.api`. Keep it small and documented.
6. **Tags for groups, config for numbers.**
7. **A GameTest per extension point**, using the GameTest-only datapack (`resources/gametest_pack`, namespace `void_reclaimer_test`, loaded by `GameTestPack` only on the GameTest server) and test listeners (`TestEventListeners`, acting only on tagged test players).
8. **This list is kept current:** every new extension point is added below in the same change.
9. **Saves and data stay loadable:** ids default to our namespace when bare (`ModCodecs.ID`), unknown ids are kept rather than dropped, and built-in values keep their meaning (e.g. dust kind order keeps cloud generation identical).

The table of extension points is in `docs/design/extension-points.md`.

### Fixed sets (enums by design)
- `HostRole` (`link`): what a `BodyHost` is for (shell, wreck, mirror). Each is a rule of remote control, not content; an unknown saved role reads as a shell, so a body is never lost.
- `ShellOrder` (`link`): what a shell nobody is in does (hold, follow, come back). Each is a rule of remote control, not content; an unknown saved order reads as a hold.
- `GravityMode` (`space`): what a Gravity Generator's field pulls toward (itself, or the face it stands on). Each is a rule of the field's math, not content; an unknown saved mode reads as a plane.
- `ShellLinkEvent.Reason` (`api.event`): why a link ended (left, signal lost, body lost). Each is a rule of remote control, not content.
- `ShellPrices` (`link`): the settings of the `link.shellPrices` config choice. Each is a preset of recipes, and new prices come from datapack recipes.
- `RelicScanner.Size` (`relic`): what a Relic Scanner tells apart, read from a design's length. Each is a word on the HUD, not content.
- `Archives.State` (`relic`): what a Monolith's archive slot is doing, for its screen. Each is a line of text, not content.
- `ArtifactStat` (`api.relic`): what an artifact's traits can change. Each needs its own rule where the game reads it; new traits come from datapacks.
- `ModuleKind` (`api.body`): the mount kinds sections offer (core, thruster, storage, sensor, tool, cosmetic, utility). Each has its own rule in `BodyStats`; new behaviour comes from new modules of these kinds (tools: `ToolModuleType`). Sections themselves are open (socket types are free ids).

## Conventions
- Use `VoidReclaimer.id(path)` for every `ResourceLocation` in our namespace.
- Client-only classes stay under `client/` and are reached only from `VoidReclaimerClient` or `@EventBusSubscriber(value = Dist.CLIENT)`.
- Prefer datagen over hand-written JSON for recipes, loot tables, tags, lang, block states, and item models. Dimension/worldgen JSON can be hand-written datapack files.

# Void Reclaimer — Project Plan & Rules

You are an expert Java developer and Minecraft modder specializing in NeoForge for Minecraft 1.21.1. "Void Reclaimer" is a singleplayer zero-gravity progression and factory-automation mod.

**New session?** Read only `HANDOFF.md`'s "Where things stand" and "The owner's standing rules". The rest when the task calls for it: `docs/progression.md` before changing unlocks or progression (the owner's decisions); `docs/debug-commands.md` (see "Debug tools"); `PROGRESS.md` never whole (1.9 MB): its "Ideas for the owner" and "Decisions pending" at the top (the open known issues are in `docs/known-issues.md`, by area), grep for the rest; entries to 2026-11-06 and the accepted older defaults are archived word for word in `docs/history/` (grep there too); only the `docs/progress/*.md` the task touches; the design doc for the area (see "Design docs").

## Vision
The player is a nameless AI consciousness. There are no enemies and no combat: the danger is the environment and your own flying (`docs/design/plans.md`, "Danger"). The whole story: `docs/design/plans.md`, "Vision & lore".

## Core design
1. **Spawn:** The player never spawns in the Overworld. New players and respawns always go to `void_reclaimer:deep_space`.
2. **Zero-G flight:** Vector thrust with momentum and drift. There is no gravity, hunger, or fall damage. Handling scales with the body's total mass and thrusters.
3. **Cosmic Dust:** Invisible clouds defined by 3D noise. Inside a cloud, the AI feels drag and passively gains dust. No particles. The AI finds clouds by the slowdown and its dust meter. A craftable **Dust Sensor** module adds HUD markers showing the current cloud's extent and density.
4. **Internal Replicator:** A built-in virtual GUI opened by keybind. Turns dust into early tools, basic machines, and the Mechanical Drill.
5. **Freeform modular body:** Assembled from parts: frame, core, thrusters, tools, storage, and sensors. Each frame belongs to a size class: Drone, Mech, Ship, Shuttle or Titan (datapack size classes can add more). The size class sets the body's scale, part slots, mass budget, and which parts fit. Progression means unlocking larger frames and better parts. Parts render on the body. Upgrading to a bigger frame transfers compatible parts.
6. **Asteroids:** Floating voxel rock and ice clusters. Mining requires a drill-type part; a big body ramming fast enough shatters rock.
7. **Stations:** Single-block machines for early/mid game, multiblock structures for late game. All float in the void. Helper drones fly items between stations.
8. **Endgame:** An Atmospheric Portal leads to `void_reclaimer:ruined_earth`. There, Terraforming Spires restore it one 256-block sector at a time, one Spire per sector of a 4 x 4 grid (`docs/design/earth.md`).

## Technical constraints (follow exactly)
- Namespace `void_reclaimer`. NeoForge 21.1.x, Java 21, **ModDevGradle** with Parchment mappings.
- Dependencies: **Create** (required) for kinetics, machines and the art style; **Create Aeronautics** (required, bundles Simulated and Offroad) and **Sable** (required, its physics engine) for ships and sub-levels; **GeckoLib** for body, part, and helper-drone models/animations. **JEI** for recipe categories for the replicator and machines. Also required: **Create Crafts & Additions**, **Create Propulsion**, **TFMG** and two small Create addons (advanced electricity, advanced computer technic); optional: **CC: Tweaked** (peripherals, `compat/cc`) and Jade. The generated `neoforge.mods.toml` is the true list (`docs/toolchain.md`). Look up current compatible versions; don't guess.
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
6. Record what was finished and any known issues in a new file `docs/progress/<slug>.md`, one per PR (a known issue also gets a line in `docs/known-issues.md`, and the PR that fixes one deletes its line), so PRs never conflict over the same spot; `python3 tools/progress_fold.py` folds them into `PROGRESS.md`, in a docs-only PR or in a phase's last code PR (`SHIP_FOLD=1 tools/ship.sh`; owner, 2026-11-11; see `docs/progress/README.md`). Change `CLAUDE.md` or `HANDOFF.md` only when a rule, a settled decision or a working trick changes.
7. **Small pull requests (the owner's rule, 2026-10-29).** One change per PR, a few files, reviewable in minutes. A phase is split into several PRs (for example data and registry, then logic, then client rendering), each of which builds and passes tests alone. Art drops, docs and refactors are their own PRs, but a docs-only change may ride along with the nearest code PR. Never let a branch collect unrelated work. Branch from the latest `main`, and restart the branch after its PR merges. Client-only UI work lands one plan step per PR (owner, 2026-11-07); server, save and networking changes stay small.
8. **Local checks gate a merge; CI runs on `main` (owner's rule, 2026-11-01).** A branch merges once `tools/verify.sh` passes, with no CI run and no wait: `tools/land.sh BRANCH` refuses a branch that has not passed here, or on a stack above it (`tools/verified.sh`). The full set (`tools/ci-local.sh`, a clean checkout with real saves) runs on `main` after every tenth merge that changes game code, and within five more game-code merges or an hour of one that touches saved data, chunk handling or a restart test, so two such merges share a run (owner, 2026-11-28, it was straight after; tests, tools and docs alone do not count; the count is read from git, `tools/ci_due.py --status`): on whichever machine is idle (owner, 2026-11-11): the Omen while it waits on the owner or a stretch has just ended, the ThinkPad T14 (`reclaimer-t14`) otherwise, and the Omen when the T14 is offline or has not acked within 10 minutes (owner, 2026-11-16), but never while the Omen is shipping, up to a ceiling: once a run has been due for an hour, or five more game-code merges have landed on top of it (`ci_due.py` says "overdue"), the Omen finishes the ship in hand, pauses and runs it (owner, 2026-11-28); whoever runs it reads the result and tells the other. The forge (Forgejo since 2026-11-04, after GitHub suspended the account) has no CI runner yet. A red `main` gets a follow-up PR straight away, as the next thing done. A flaky test gets a root-cause fix, not a re-run. The full set runs the main suite in a new shuffled batch order each time (owner, 2026-11-27): a red one is replayed with its seed, then in the fixed order, and one that fails only shuffled is an order bug for `docs/known-issues.md` (`docs/testing.md`).
9. **Reviewer agent (owner's rule, 2026-10-30).** `.claude/agents/reviewer.md` is an independent Opus reviewer for a finished diff. Use it only when absolutely necessary: a risky change to gameplay logic, saved data, networking or an extension point. Never for routine, small or client-only PRs, and never to edit files. Other work stays in the main session: helpers start without context and parallel helpers conflict on `CLAUDE.md`, `PROGRESS.md` and the lang provider.
10. **Collaborate: speak up (owner's rule, 2026-10-31; applies to every session and every agent).** We build this mod together. While building, reading the code or reading the story, tell the owner whenever you see something worth saying: a debug tool, menu, item or command that would make the mod easier or faster to build, or any recommendation on design, story, balance, code or workflow. Say it when you see it, briefly, with why it helps; do not build a new idea without the owner's yes. **During an unattended stretch ("x hours without interrupting") do not interrupt:** add it to "Ideas for the owner" at the top of `PROGRESS.md` and raise the list when the stretch ends. Whoever spawns an agent passes this rule on, and an agent reports its ideas back in its result.
11. **The mods (owner's rule, 2026-11-28).** The Claude Code mods the rules lean on live in `tools/claude-mods/` (`reclaimer-guard`, `solo`; `tools/install-mods.sh` installs them). Agents maintain them, with two limits. **A change that removes or weakens a refusal** (any rule the guard enforces, solo's install check) **is a still-wait item:** a row on the decisions page, and no merge before the owner's Keep; `tools/mods_refusals.py` fails `tools/verify.sh` for one with no approved row. Adding rules, fixing bugs and anything that leaves every refusal in place ships as normal. **Every merge that touches `tools/claude-mods/` gets a "decided alone, yours to undo" row** with one line on what changed, named in its note as `Mods row: ID` (`tools/ship.sh` refuses without it).

## Where text goes (owner's rule, 2026-11-06)
Keep a session's start light and lose nothing. This file: rules and the map, under 17,000 characters (`ContextSizeTest`). `HANDOFF.md`: current state and the standing rules; machine facts in `docs/machine.md`. Reference in `docs/` (`design/`, `testing.md`, `toolchain.md`, `debug-commands.md`). How-to in a skill under `.claude/skills/`, its description saying when to use it. An area's invariants, the ones reviews caught, in that area's own `CLAUDE.md` (under 3,000 characters; `ship/motion`, `link`, `railgun`, `space/hold`, `helper`). A move takes every fact; only true duplicates go.

## Toolchain and performance mods
Versions, the generated `neoforge.mods.toml` and the Gradle commands (`build`, `runGameTestServer`, `runClient`, `runData`): `docs/toolchain.md`. The mod must work alongside **Sodium, ModernFix, FerriteCore, and ImmediatelyFast** (always in dev runs; Iris unsupported). Their rules are in `docs/toolchain.md`: read them before touching rendering, the HUD, screens, models, resource loading or block states.

## Testing
- Unit tests: pure logic only. Keep simulation math in config-free functions (`FlightPhysics`, `EnergyTicker.simulate` with `EnergyRules`) so it can be tested here. **Before you write, run or read a GameTest, load the `gametest` skill.** Unit tests, `fastTest` and CI: `docs/testing.md`.
- Every phase adds unit tests and GameTests for its logic.
- Verify new tests can fail: break the feature and check that the test catches it, with `tools/fault.py`, which reads the failure and restores the code.
- Run `./gradlew fastTest` before each commit: a filtered GameTest run doesn't compile or run the unit tests. `tools/ship.sh` does it, then verifies and lands.
- In-game client checks still happen for visuals, input, and HUD (the `client-test` skill).

## Debug tools
**Every debug command, key and script is listed in `docs/debug-commands.md` (the owner's rule, 2026-11-01). Read it before you click through a screen, write a throwaway test or suggest a new tool: what you want may already exist.** A new one goes there in the same PR, and `DebugCommandsListedTest` fails otherwise. Whoever spawns an agent passes this on. Use these before guessing from pixels. If one is missing, say so (workflow rule 10).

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
- `extension-points.md`: any registry, data component, tag, event or enum; every new extension point goes here, every enum in its "Fixed sets"
- `structure.md`: adding a package
- `art.md`: art, textures, models, the Retro Diffusion tools
- `hit-boxes.md`: big-body collision, heading, anything that moves a big body
- `ui.md`: client/hud/, client/screen/, client/input/, key bindings, client config, any text the player reads, the first hour
- `docs/debug-commands.md`: any check in the game, any throwaway test, any new debug tool
- `docs/ponder-catalog.md`: any Ponder scene, any Create rig for a test
- `docs/progression.md`: any recipe, milestone or gate; `docs/recipes.md` and `docs/reachability.md` are generated beside it
- `original-phases.md`: history only

**Standing rule:** every new block or item with state or actions gets a CC: Tweaked peripheral in the same PR (`docs/design/ships-and-stations.md`, the `new-block` skill).

## Extensibility (strict)
Void Reclaimer is built to be extended by datapack makers, addon developers and KubeJS (through datapacks and events). Every change keeps it that way:
1. **Data first.** Content and tuning that a datapack could reasonably change lives in data files (datapack registries, recipes, tags), not code.
2. **Registries, not enums, for open sets.** An enum is allowed only for a set that is fixed by design, and is listed under "Fixed sets" in `docs/design/extension-points.md`.
3. **Behaviour through registered interfaces.** Game logic never checks for specific items (`stack.is(ModItems.X)`); it asks a component, a tag or a registered type.
4. **Events at key moments.** Fire a NeoForge event (in `com.voidreclaimer.api.event`) wherever an addon could reasonably want to react or change the outcome.
5. **Public API package.** Registry keys, registry element types, extension interfaces and events live in `com.voidreclaimer.api`. Keep it small and documented.
6. **Tags for groups, config for numbers.**
7. **A GameTest per extension point**, using the GameTest-only datapack (`resources/gametest_pack`, namespace `void_reclaimer_test`, loaded by `GameTestPack` only on the GameTest server) and test listeners (`TestEventListeners`, acting only on tagged test players).
8. **This list is kept current:** every new extension point is added to `docs/design/extension-points.md` in the same change.
9. **Saves and data stay loadable:** ids default to our namespace when bare (`ModCodecs.ID`), unknown ids are kept rather than dropped, an item with any component from a gone mod is kept whole as saved and never read without it ("can't be read" is strict), and built-in values keep their meaning (e.g. dust kind order keeps cloud generation identical).

The table of extension points, and the fixed sets (enums by design), are in `docs/design/extension-points.md`.

## Conventions
- Use `VoidReclaimer.id(path)` for every `ResourceLocation` in our namespace.
- Client-only classes stay under `client/` and are reached only from `VoidReclaimerClient` or `@EventBusSubscriber(value = Dist.CLIENT)`.
- Prefer datagen over hand-written JSON for recipes, loot tables, tags, lang, block states, and item models. Dimension/worldgen JSON can be hand-written datapack files.

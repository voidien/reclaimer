# Void Reclaimer — Project Plan & Rules

You are an expert Java developer and Minecraft modder specializing in NeoForge for Minecraft 1.21.1. "Void Reclaimer" is a singleplayer zero-gravity progression and factory-automation mod.

**New session?** Read `HANDOFF.md` (the current state: what is next and what waits on the owner; it is short). The rest when the task calls for it: `docs/progression.md` before changing unlocks or progression (the owner's decisions); `docs/debug-commands.md` (see "Debug tools"); `PROGRESS.md` never whole (2.6 MB): its "Ideas for the owner" and "Decisions pending" at the top (the open known issues are in `docs/known-issues.md`, by area), grep for the rest; entries older than two weeks and the accepted older defaults are archived word for word in `docs/history/` (grep there too); only the `docs/progress/*.md` the task touches; the design doc for the area (see "Design docs").

## Vision
The player is a nameless AI consciousness. There are no enemies and no combat: the danger is the environment and your own flying (`docs/design/plans.md`, "Danger"). The whole story: `docs/design/plans.md`, "Vision & lore".

## Core design
1. **Spawn:** The player never spawns in the Overworld. New players and respawns always go to `void_reclaimer:deep_space`.
2. **Zero-G flight:** Vector thrust with momentum and drift. There is no gravity, hunger, or fall damage. Handling scales with the body's total mass and thrusters.
3. **Cosmic Dust:** Invisible clouds defined by 3D noise. Inside a cloud, the AI feels drag and passively gains dust. No particles. The AI finds clouds by the slowdown and its dust meter. A craftable **Dust Sensor** module adds HUD markers showing the current cloud's extent and density.
4. **Internal Replicator:** A built-in virtual GUI opened by keybind. Turns dust into early tools, basic machines, and the Mechanical Drill.
5. **Freeform modular body:** Assembled from parts: frame, core, thrusters, tools, storage, and sensors. Each frame belongs to a size class: Drone, Diver, Mech or Colossus (datapack size classes can add more). The size class sets the body's scale, part slots, mass budget, and which parts fit. Progression means unlocking larger frames and better parts. Parts render on the body. A body stays the frame it was built on: a bigger one is made whole as its Remote Shell, set down and climbed into; the old one stays parked.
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
Each rule in full, with its dates and reasons: `docs/standing-rules.md`.
1. (Done) Save plan, propose structure, create build files, confirm `./gradlew build`.
2. Before each phase: ask clarifying questions about any open design choice, then list files to create/change. Wait for go-ahead.
3. During a phase: write complete, working code. No logic placeholders like `// TODO: add logic`. Placeholder textures/models are allowed and must be listed at the end.
4. After a phase: run `./gradlew build` and fix all errors. Give a short in-game test checklist and commit with a message naming the phase.
5. If unsure whether an API exists in 1.21.1, say so and check (decompiled sources / docs) instead of guessing.
6. Each PR records what it finished in its own `docs/progress/<slug>.md`, and each known issue gets its own file in `docs/known-issues/` (the fixing PR deletes it; `tools/known_issues.py` builds `docs/known-issues.md`, never edited by hand). `python3 tools/progress_fold.py` folds the notes into `PROGRESS.md`, in a docs-only PR or a phase's last code PR (`SHIP_FOLD=1 tools/ship.sh`; `docs/progress/README.md`). Change `CLAUDE.md` or `HANDOFF.md` only when a rule, a settled decision or a working trick changes.
7. **Small pull requests (owner, 2026-10-29).** One change per PR, a few files, reviewable in minutes; a phase is several PRs, each building and passing tests alone. Art, docs and refactors are their own PRs (a docs-only change may ride with the nearest code PR). Branch from the latest `main`; restart the branch after its PR merges. Client-only UI work lands one plan step per PR.
8. **Local checks gate a merge; CI runs on `main` (owner, 2026-11-01).** A branch merges once `tools/verify.sh` passes (`tools/land.sh` refuses one that has not, `tools/verified.sh`). The full set runs on the GitHub mirror's Actions on every code push to `main`: `python3 tools/ci_gh.py` reads it; after every tenth game-code merge, or sooner after one touching saved data, chunk handling or a restart test (`tools/ci_due.py --status`), record its green run (`--record`). A red `main` gets a follow-up PR as the next thing done; a flaky test gets a root-cause fix, not a re-run (`docs/testing.md`, "CI").
9. **Reviewer agent (owner, 2026-10-30).** `.claude/agents/reviewer.md` reviews a finished diff only when a change is risky to gameplay logic, saved data, networking or an extension point; never for routine, small or client-only PRs, never to edit files.
10. **Collaborate: speak up (owner, 2026-10-31; every session and agent).** Tell the owner, briefly and with why, whenever you see a useful debug tool, menu, item or command, or any recommendation on design, story, balance, code or workflow; build no new idea without the owner's yes. **During an unattended stretch do not interrupt:** add it to "Ideas for the owner" at the top of `PROGRESS.md`. Whoever spawns an agent passes this on, and an agent reports its ideas back.
11. **The mods (owner, 2026-11-28).** The Claude Code mods in `tools/claude-mods/` (`reclaimer-guard`, `solo`, `answers-export`; `tools/install-mods.sh`) are maintained by agents. **A change that removes or weakens a refusal is a still-wait item:** a decisions-page row and no merge before the owner's Keep (`tools/mods_refusals.py` fails `tools/verify.sh` otherwise). Every merge touching `tools/claude-mods/` gets a "decided alone, yours to undo" row, named in its note as `Mods row: ID` (`tools/ship.sh` refuses without it).

## The owner's standing rules
Short here; each in full, with its dates and reasons, in `docs/standing-rules.md` (read it before changing how a stretch, a page, a report or an agent works). What waits on the owner is in `HANDOFF.md`; the CC-peripheral rule is under "Design docs".
- **New features:** ask the open design questions, then give a file list, then wait for a go. **More than 3 questions go on a decisions page** (checkbox examples, a recommended one first, a notes box; answers read with `export_answers`); 3 or fewer through AskUserQuestion, recommended first. Bug fixes and root-cause fixes of flaky tests go straight to a PR. In an unattended stretch, take the safest reversible default for every open choice and record it under "Decisions pending (for the owner)" in `PROGRESS.md`.
- **Decide and log (owner, 2026-11-27, widened 12-04):** **tools, tests and debug aids**; **wording, hints and screen layout**; and **implementation details no player sees, no save keeps and the API does not show** are decided alone, at once, and logged as a row in "Decided alone, yours to undo" on the Running Decisions page (boxes "Keep" / "Undo it"; untouched is kept; an "Undo it" is the next thing built). **Always questions:** numbers and balance, gameplay rules, saved data, the API and the CC scripting surface, config ids and tags, story text and new names, and art. How to write a row: the `decision-page` skill.
- **Away-work:** only after a stretch the owner opted in with "go on tonight" (or `/solo tonight`): the `away-work` skill.
- **The Running Decisions page** (https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs) is where open questions live: every default taken alone goes on it as well as under "Decisions pending" in the PR's note; open rows grouped by topic, each group with a take-the-recommended button; answered rows go to `docs/history/running-decisions-answered.md`, and their bullets leave `PROGRESS.md` for `docs/history/` word for word. Link it in a stretch's final report.
- **Small PRs and merging:** one change each, branched from the latest `main`, never pushed to `main`, stacked only when a change needs one that hasn't landed. Merge your own branch once `tools/verify.sh` passes (`tools/ship.sh`, or `tools/land.sh BRANCH "title" body.md`), then delete it (`docs/machine.md`). If the auto-mode classifier blocks something, say so and stop; never work around it.
- **Before every merge:** `tools/verify.sh` (the `verify` skill): the build, both GameTest suites, `runData` when datagen is touched (commit `src/generated`), the tool tests when tools are touched. Client, test, tool and docs changes skip the GameTests (they run on `main`); a docs branch touching a file the unit tests read (`tools/rule-files.txt`) runs `fastTest`. **Stacks:** run `tools/verify.sh all` once, on the top branch with every branch below merged in.
- **Tests:** every feature adds unit tests and GameTests, each mutation-checked with `tools/fault.py`; a flaky test gets a root-cause fix, never a skip or a rerun. Player text that states a rule gets a test of that rule in the same PR, and is looked at in the test client (the `client-test` skill) before the stretch ends; `tools/ship.sh` warns when a note has no `Client look:` or `Not seen in a client:` line.
- **Docs:** every PR adds its own `docs/progress/<slug>.md` (never edit `PROGRESS.md` in a feature PR). `HANDOFF.md` holds only the current state (what is next, what waits on the owner, the pages, the last full CI). Fold at a session's end in a docs-only PR, or with `SHIP_FOLD=1` on a phase's last code PR. No model names in commits, PRs or code; name the phase in the commit message.
- **A fresh conversation starts with `tools/stretch-status.sh`.**
- **In a stretch, use the waits and keep the context small:** while a ship, CI or client check runs in the background, start the next item in another free worktree (Gradle through `tools/heavy.sh`). Read ranges, not whole files; `grep -l`/`-c` before `-n`; `git log --oneline -N` and `--stat` first; `tail` long logs; crop screenshots; save page answers with `export_answers`, never inline.
- **Ideas and the standing yes:** at a stretch's end its new ideas go on the Running page with Build it / Later / No, Later recommended. Read-only debug commands and test helpers touching no saves, networking or gameplay may be built without asking once a stretch runs out of approved work, each listed in `docs/debug-commands.md`.
- **Reports:** one per stretch, at the wrap-up, with three counts: open rows on the pages, ideas added and ideas pruned; work merged after an earlier note goes into it, not an addendum.
- **The T14:** while it is down, the Omen takes its lane (recipes and prices, the Fabricator, CC programs); it runs no full CI since 2026-12-09.
- **Agents (`docs/agent-tiers.md`):** the reviewer only per rule 9; other agents only when they save real time. **Spend on building, not checking:** a tool, test or docs change under about 100 lines is written in the main session with no agent and gets at most one check; only must-fix findings are fixed, in the branch, with no recheck. **Every spawn names its model and effort** by the table, and its label carries the tier tag (`build[opus-medium]:slug`); no agent idles over about 4 minutes on a heavy job (`tools/heavy.sh --wait`); work that must outlive a reboot is committed or kept in `~/Projects/reclaimer-audit/`, never only under `/tmp`. **Save tokens (owner, 2026-12-25):** short conversations, a fresh agent per job, long output to a file, searches to subagents (`docs/standing-rules.md`, "Tokens"). Whoever spawns an agent passes this on.
- **Other mods' code:** reading it is fine (Sable's included: names, `javap`, published sources jars); never copy it into ours, never edit their files. If the classifier blocks a read, stop and put a row on the Running page.
- **Retro Diffusion:** only the owner runs a paid job, in their own terminal with their key in `$RD_API_KEY`: never ask for it, store it or print it.

## Where text goes (owner's rule, 2026-11-06)
Keep a session's start light and lose nothing. This file: rules, the owner's standing rules (short; in full in `docs/standing-rules.md`) and the map, under 27,000 characters (`ContextSizeTest`). `HANDOFF.md`: the current state only, under 8,000 (owner, 2026-11-28; the two caps were 17,000 each, with the standing rules in `HANDOFF.md`); machine facts in `docs/machine.md`. Reference in `docs/` (`design/`, `testing.md`, `toolchain.md`, `debug-commands.md`). How-to in a skill under `.claude/skills/`, its description saying when to use it. An area's invariants, the ones reviews caught, in that area's own `CLAUDE.md` (under 3,000 characters; `ship/motion`, `link`, `railgun`, `space/hold`, `helper`, `control`). A move takes every fact; only true duplicates go.

## Toolchain and performance mods
Versions, the generated `neoforge.mods.toml` and the Gradle commands (`build`, `runGameTestServer`, `runClient`, `runData`): `docs/toolchain.md`. The mod must work alongside **Sodium, ModernFix, FerriteCore, and ImmediatelyFast** (always in dev runs; Iris unsupported). Their rules are in `docs/toolchain.md`: read them before touching rendering, the HUD, screens, models, resource loading or block states.

## Testing
**Before you write, run or read a GameTest, load the `gametest` skill.** Every test is seen to fail first (`tools/fault.py`; "The owner's standing rules", "Tests"). Pure-logic unit tests, `fastTest` before each commit, client checks and CI: `docs/testing.md`.

## Debug tools
**Every debug command, key and script is listed in `docs/debug-commands.md` (the owner's rule, 2026-11-01). Before you click through a screen, write a throwaway test or suggest a new tool, find it with `python3 tools/debug_lookup.py <what you want to do>` and read the rows it names (owner, 2026-12-02): what you want may already exist.** A new one goes in the list in the same PR, and `DebugCommandsListedTest` fails otherwise. Whoever spawns an agent passes this on. Use these before guessing from pixels. If one is missing, say so (workflow rule 10).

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
- `docs/debug-commands.md` (search it with `tools/debug_lookup.py`): any check in the game, any throwaway test, any new debug tool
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
6. **Tags for groups, config for numbers;** our materials take shared `c:` tags (owner, 12-07).
7. **A GameTest per extension point**, using the GameTest-only datapack (`resources/gametest_pack`, namespace `void_reclaimer_test`, loaded by `GameTestPack` only on the GameTest server) and test listeners (`TestEventListeners`, acting only on tagged test players).
8. **This list is kept current:** every new extension point is added to `docs/design/extension-points.md` in the same change.
9. **Saves and data stay loadable:** ids default to our namespace when bare (`ModCodecs.ID`), unknown ids are kept rather than dropped, an item with any component from a gone mod is kept whole as saved and never read without it ("can't be read" is strict), and built-in values keep their meaning (e.g. dust kind order keeps cloud generation identical).

The table of extension points, and the fixed sets (enums by design), are in `docs/design/extension-points.md`.

## Conventions
- Use `VoidReclaimer.id(path)` for every `ResourceLocation` in our namespace.
- Client-only classes stay under `client/` and are reached only from `VoidReclaimerClient` or `@EventBusSubscriber(value = Dist.CLIENT)`.
- Prefer datagen over hand-written JSON for recipes, loot tables, tags, lang, block states, and item models. Dimension/worldgen JSON can be hand-written datapack files.

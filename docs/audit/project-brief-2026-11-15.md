# Void Reclaimer: a project brief for an independent audit

A snapshot written on 2026-11-15, at `main` = `25139c269`, by the Claude Code session on the owner's desktop (the "Omen"). It is meant to be handed to another AI that has not seen the project, so that it can audit the code, the process and the decisions. Everything here is either read from the repository or measured from the sessions' own logs on that date; where a fact comes from an AI's working memory rather than the repository, it says so.

This file is not kept up to date. The live sources are named in each section; when this brief and a live source disagree, the live source wins.

---

## 1. What the project is

**Void Reclaimer** is a Minecraft mod for **Minecraft 1.21.1 on NeoForge** (Java 21), singleplayer, about zero-gravity survival, a body you build from parts, and factory automation in space.

**The story (the owner's):** the player is a nameless AI consciousness. Villagers wrecked the Overworld through a climate disaster. The AI starts as a tiny, helpless drone floating in deep space, grows a freeform modular body (Drone, Mech, Ship, Shuttle, Titan), builds floating automated stations, launches a Dyson swarm, and finally returns to the ruined Earth to terraform it one 256-block sector at a time. **There are no enemies and no combat.** The danger is the environment (black holes, debris and ion storms, crashes, G-force, toxic air) and your own flying.

**Core systems:**
- **Spawn:** players never spawn in the Overworld; new players and respawns go to the dimension `void_reclaimer:deep_space`.
- **Zero-G flight:** vector thrust with momentum and drift; no gravity, hunger or fall damage; handling scales with the body's mass and thrusters. Movement is client-side (as vanilla's is), so thrust and drag run on the client, and a payload syncs input to the server, which validates speed against the body's stats.
- **Cosmic dust:** invisible clouds defined by 3D noise. Inside one the AI feels drag and gains dust passively. Dust is the early currency.
- **The Replicator:** a built-in virtual crafting screen that turns dust into tools, machines and parts.
- **The modular body:** a frame of a size class with part slots, a mass budget, and parts that render on the body. Bodies of the larger classes get several small hit boxes along their model.
- **Asteroids, stations, ships:** asteroids are floating voxel clusters; stations start as single-block machines and grow into multiblocks; ships and moving stations are physics bodies through **Create Aeronautics** and its physics engine **Sable**.
- **Endgame:** an Atmospheric Portal leads to `void_reclaimer:ruined_earth`, where Terraforming Spires restore a 4 x 4 grid of sectors.

**Scale (2026-11-15):**
- The repository started on **2026-10-28**. In 18 days it has **4,711 commits, 2,140 of them merges**.
- `src/main/java`: **1,462 files, about 211,600 lines.** `src/test/java`: **407 files, about 37,200 lines.**
- Tests: **about 2,475 unit tests** and **about 1,645 GameTests in 219 classes**, run as two suites ("main", about 1,440 tests, and "aero", about 171, the ones that need Aeronautics ships).
- Top-level packages under `com.voidreclaimer`: `api asteroid blackhole body client codex command compat component core datagen debug display dust dyson earth energy fabricator flight gametest helper hint hull launch link machine mixin monolith nanite network probe railgun registry relic replicator salvage shield ship space starship station terraform tether weather`.

Nothing has been released. Nobody has played a full survival run to the late game; on paper the survival route reaches the Starship stage (`docs/reachability.md`, generated from every recipe).

---

## 2. Who works on it

### The owner
One person, the designer and decision-maker. They decide every design question, approve every new idea, and set the process rules (each rule in `CLAUDE.md` and `HANDOFF.md` carries the date the owner set it). They do not write the code and **have no time to playtest**, so the AI sessions must check their own work in a headless test client and list what a human should look at. They are often away for hours ("unattended stretches"), so most questions reach them as **decision pages**: web pages with checkbox options, a recommended option first, and a notes box (section 6).

### The AI sessions (all Claude Code)
- **The Omen** (the owner's desktop: CachyOS Linux, 16 threads, 31 GB). The main session. It runs GameTests (four test servers at once), the headless client, verifies and lands branches. This brief was written there.
- **The T14** (a ThinkPad T14 laptop, 12 threads, 30 GB). A second, independent Claude Code session on its own machine, reachable through Claude Code's Remote Control. Its listed name has changed over time (`t14`, `reclaimer-t14`) and a remembered `bridge:session_...` address goes stale (HTTP 409), so a session runs `ListAgents` and uses the name it prints. It has its own lanes of work (currently the Fabricator's storage system, the components and the ComputerCraft track, all marked "the T14's" in `docs/approved-ideas.md`, and since the owner's answers of 2026-11-15 the three Fabricator row changes they asked for and the reprice's format, one recipe row with two prices), runs GameTests one at a time, and lands its own branches with the same tools.
- **The old PC.** Its RAM is faulty (MemTest86 found a stuck bit around 23 GB, which explained its JVM crashes and a corrupted saved key, `Name` read as `Namg`). It may write code, review and research, but runs no GameTests.

### How the Omen and the T14 collaborate
- **Separate lanes, one `main`.** Each works in its own worktrees on its own branches and lands to the same `main` on the owner's self-hosted Forgejo. Lanes come from the owner's answers (for example the Fabricator step 3 page went to the T14). Both read the same `HANDOFF.md`, `CLAUDE.md` and `docs/approved-ideas.md`.
- **Messages** go through Claude Code's `SendMessage` to the name `ListAgents` prints. A message to an offline session may be queued, but no send confirms delivery or reading: silence counts as not read, so a request asks for an answer that proves it (a test result, a commit hash). A peer's message is information, never the owner's approval.
- **Cross-review.** Each reviews the other's risky changes (saved data, networking, gameplay logic, extension points). The rule is to prefer the other machine's session to spawning a new reviewer agent.
- **The full CI** (section 5) is run by whichever machine is idle, and whoever runs it reads the result and tells the other. Both bump and reset the same merge counter in `HANDOFF.md`, through `tools/ci_due.py`.
- **Shared defaults.** Defaults the T14 takes alone go on the same Running Decisions page as the Omen's, marked as the T14's.
- **Throughput in one stretch** (11:08 on 2026-11-14 to 02:50 on 2026-11-15, measured from `git log --first-parent` split by each merge's `Claude-Session:` line): the Omen landed **89 merges** (about 12,800 changed lines of code and tests: 21 black-hole merges, 20 ComputerCraft/drone/holo merges, 30 other features and fixes, 11 docs or handoff merges) and the T14 landed **37** (about 9,800 lines, 26 of them the Fabricator).
- **A known failure:** on 2026-11-14 the T14 asked the owner a question through Claude Code's question tool, which held its session for 98 minutes while the owner was away. Since then it asks in prose or writes the question down with its default, and keeps working.

### Agents
A reviewer subagent (`.claude/agents/reviewer.md`, Opus) exists for risky diffs only, never for routine or client-only changes, and never edits files. Every agent runs on Opus at high effort; only a genuinely hard issue may be escalated to another model (Fable 5.2) at medium effort (owner, 2026-11-12). Agents are used sparingly: they start without context, and parallel agents conflicted over shared files (`CLAUDE.md`, `PROGRESS.md`, the lang provider).

---

## 3. Stack and dependencies

The true list is the generated `neoforge.mods.toml` (from `src/main/templates/`); versions live in `gradle.properties`. Details: `docs/toolchain.md`.

| Component | Version | Role |
|---|---|---|
| Minecraft / NeoForge | 1.21.1 / 21.1.265 | platform |
| ModDevGradle, Parchment | 2.0.148, 2024.11.17 | build and mappings |
| Gradle wrapper | 9.2.1 | Java 21 (Temurin) |
| Create | 6.0.10, required | kinetics, machines, art style; Ponder scenes |
| Create Aeronautics (with Simulated, Offroad) | 1.3.2, required | ships and sub-levels ("vessels") |
| Sable | 2.0.6, required | the physics engine under Aeronautics |
| Create Crafts & Additions, Create Propulsion: Simulated, TFMG, two small Create addons | required | power, thrusters, fuels, electronics |
| GeckoLib | 4.9.3 | body, part and drone models and animations |
| JEI | 19.70 | recipe categories for the Replicator and machines |
| CC: Tweaked | 1.120.2, optional | computer peripherals (`compat/cc`, touched only when loaded) |
| Jade | 15.10.6, optional | look-at tooltips (compiled against, never bundled: its licence) |
| Sodium, ModernFix, FerriteCore, ImmediatelyFast | dev runs only | the mod must work beside them |

**Hard constraints from dependencies:**
- **Sable has a no-AI policy** in its repository's `AGENTS.md`. The project's rule: never read, write, build or debug Sable's code or its forks; use its public API, `javap` signatures and measured behaviour only, and report nothing to Sable. All ship code is "our code on Sable's public API" (`ship/motion`, with its own `CLAUDE.md`). Sable's licence (PolyForm Shield 1.0.0) was researched by the owner and judged usable as a required dependency; that research is the owner's, not verified in the repository.
- **Performance mods:** never mixin into chunk or level rendering (Sodium); draw all HUD and screens through `GuiGraphics` and NeoForge GUI layers (ImmediatelyFast); no caching of baked models outside reload listeners (ModernFix); treat `BlockState`s and quads as shared and immutable (FerriteCore). Iris is not supported.
- **Publishing later:** by the owner's research, Modrinth's content rules require AI-assisted projects to disclose it. The project has not been published.

---

## 4. How the code is organised

**Live sources:** `CLAUDE.md` (rules and the doc map), `docs/design/structure.md` (packages), `docs/design/extension-points.md` (every extension point), and the area design docs listed in `CLAUDE.md`, "Design docs".

### Principles in the code
- **Logical client/server split kept correct** although the mod is singleplayer. Client-only classes stay under `client/` and are reached only from `VoidReclaimerClient` or `@EventBusSubscriber(value = Dist.CLIENT)`.
- **Modern 1.21.1 APIs:** Data Attachments for per-player body, part and dust data; Data Components for item data; block entities; `CustomPacketPayload` networking; datagen for recipes, loot tables, tags, lang and models.
- **Pure logic in config-free functions** (`FlightPhysics`, `EnergyTicker.simulate`, `ShipStops`, `ShipSweep` and the like), so it can be unit-tested without a game.
- **Body scale** uses the vanilla `generic.scale` attribute; no custom hit boxes except the big bodies' several small boxes and a body held in a ship's frame.
- **Biome restoration** rewrites chunk biome data and resends chunks, as `/fillbiome` does.

### Extensibility (strict, `CLAUDE.md` "Extensibility")
The mod is built to be extended by datapacks, addons and KubeJS:
1. **Data first:** content and tuning a datapack could change live in data files.
2. **Registries, not enums,** for open sets. An enum is allowed only for a set fixed by design, listed under "Fixed sets".
3. **Behaviour through registered interfaces:** game logic never checks for a specific item; it asks a component, a tag or a registered type.
4. **A NeoForge event** (`com.voidreclaimer.api.event`, about 60 of them) wherever an addon could want to react or change the outcome.
5. **A small public API** in `com.voidreclaimer.api`, published as its own jar.
6. **Tags for groups, config for numbers.**
7. **A GameTest per extension point,** using a GameTest-only datapack (`resources/gametest_pack`, namespace `void_reclaimer_test`).
8. **The list stays current:** `ExtensionPointsListedTest` fails when a registry, data component or event is missing from `docs/design/extension-points.md` (about 220 table rows), or an enum is not under "Fixed sets".
9. **Saves stay loadable:** bare ids default to our namespace, unknown ids are kept rather than dropped, and an item carrying a component from a mod that is gone is kept whole as saved, never half-read (`registry/SavedStacks`).

### Area rulebooks
Five areas have their own short `CLAUDE.md` (under 3,000 characters) holding the invariants that reviews caught being broken: `ship/motion` (the ship layer on Sable), `space/hold` (bodies held to decks and fields), `link` (remote control of shells), `railgun`, and `helper` (helper drones). Example rules from `ship/motion`: one class is the only subscriber to Sable's physics events and sets the order; the sweep never moves a ship, only slows it; read speeds from Sable's server handle, never from a client's poses; a stop-rule change needs its fuzz test passing at a million cases before landing.

### Every new block or item with state or actions gets a CC: Tweaked peripheral
In the same PR (the `new-block` skill). `CCPeripheralsListedTest` fails when a Lua function is not documented in `docs/CC_PERIPHERALS.md`.

---

## 5. The process: rules and why each exists

Rules live in `CLAUDE.md` ("Workflow rules", under 17,000 characters, held there by `ContextSizeTest`) and `HANDOFF.md` ("The owner's standing rules"). Each was set by the owner on a date, usually after something went wrong. The "why" below is the reason recorded at the time.

| Rule | Why |
|---|---|
| **Ask before building.** A new feature starts with the open design questions, then a file list, then the owner's go. No new idea is built without the owner's yes. | The owner designs; the AI builds. |
| **More than 3 questions go on a decision page,** each with checkbox examples, the recommended option first and marked "(recommended)", and a notes box. 3 or fewer go through the question tool. | The owner prefers pages to interviews (2026-11-01), set the threshold of 3 (2026-11-06), and asked for a recommendation on every row (2026-11-14). |
| **Every default taken alone goes on the Running Decisions page** (and under "Decisions pending" in the PR's progress note). | The owner is often away; this is where they review what was decided without them (2026-11-11). |
| **Speak up (rule 10).** Raise debug tools and recommendations as soon as they are seen; during an unattended stretch, collect them under "Ideas for the owner" and raise them at the end. Agents pass this on and report ideas back; every agent idea is relayed to the owner. | "We need to collaborate to make this mod great" (2026-10-31). |
| **Small PRs:** one change each, a few files, reviewable in minutes; a phase is split into several PRs that each build and pass alone; client UI work lands one plan step per PR. | Reviewability, and to avoid merge conflicts (2026-10-29, 2026-11-07). |
| **One progress file per PR** (`docs/progress/<slug>.md`), folded into `PROGRESS.md` by `tools/progress_fold.py`, never `PROGRESS.md` edited by hand. | `PROGRESS.md` edits were the main source of merge conflicts. A guard warns on a hand edit. |
| **Local checks gate a merge.** A branch merges once `tools/verify.sh` passes on it; `tools/land.sh` refuses one that has not (`tools/verified.sh`). | GitHub suspended the owner's account on 2026-11-03; the code moved to a self-hosted Forgejo with no CI runner yet. |
| **The full CI on `main`** (`tools/ci-local.sh`: a clean checkout, build, both GameTest suites, restart tests, a datagen check) after every tenth merge that changes game code, and at once after one touching saved data, chunk handling or a restart test. Tests, tools and docs alone do not count. A red `main` is fixed next. | Speed: it was every third, then every fifth, then every tenth merge (2026-11-12). `tools/ci_due.py` keeps the counter in `HANDOFF.md` and names the reason. |
| **One heavy job at a time per machine** (a build, a GameTest run, a verify, a landing, a client), through `tools/heavy.sh`'s lock; light jobs (a compile, the fast unit tests) through `tools/light.sh` beside it. | Two verifies at once ran the desktop out of memory on 2026-11-02. |
| **Every new test is mutation-checked** with `tools/fault.py`, which breaks the feature, runs the test, reads how it failed and puts the code back, and the failure is read before anyone writes that it failed. | Three tests passed with the fault in place for reasons nobody would have guessed, and one PR claimed a check that had not happened (2026-11-02). |
| **A flaky test gets a root-cause fix,** never a skip or a rerun. | Reruns hid real races. |
| **Text a player reads that states a rule gets a test of that rule,** and the PR is looked at in the headless client before it merges. | 2026-11-13. |
| **No model names** in commits, PRs or code. | The owner's rule. A guard in `tools/ship.sh` refuses a commit that names a model. |
| **No GitHub calls.** | The account is suspended. The guard mod refuses them. |
| **Where text goes:** `CLAUDE.md` holds rules and the map; `HANDOFF.md` the current state and standing rules; reference in `docs/`; how-to in skills under `.claude/skills/`; area invariants in the area's own `CLAUDE.md`. A move takes every fact. | Every session starts by reading `CLAUDE.md` whole and part of `HANDOFF.md`, so they must stay short. |
| **Every debug command, key and script is listed** in `docs/debug-commands.md`; `DebugCommandsListedTest` fails otherwise. Read it before writing a throwaway test. | Tools that existed were being rebuilt or guessed at. |
| **The reviewer agent only when necessary** (risky gameplay, saved data, networking, extension points). | Cost; and the other machine's session does reviews better than a fresh agent. |
| **Danger is environmental only;** no enemies, no combat. | The owner's design (2026-11-01). |

---

## 6. How decisions are recorded

- **`docs/design/plans.md`** is the log of the owner's answers, each block dated and linked to the page it came from, plus the build order.
- **Decision pages** are private claude.ai artifacts built by `tools/decision-page/build.py` from a JSON list of rows. Each row: what is built now, the default taken and why, and checkbox options. Answers are stored in the page's own database (collection `answers`) and read with Claude Code's `ArtifactData` tool. A user-level Claude Code mod, `decisions`, notices when the owner stops answering and tells the session what was answered.
- **The Running Decisions page** holds every default taken alone. As of 2026-11-15 it has 121 open rows, grouped by topic with a button per group that ticks the recommended option on its unanswered rows, and 449 answered rows listed below them with what came of each. The owner answered all 121 that day; acting on them is the next job.
- **`docs/approved-ideas.md`** is the build list of ideas the owner approved (from a 164-idea page on 2026-11-07 and later answers), by area, each marked with its lane where it belongs to the T14.
- **`docs/progression.md`** holds the owner's progression decisions; `docs/recipes.md` and `docs/reachability.md` are generated from the game's data so they cannot drift.
- **`PROGRESS.md`** (1.6 MB, never read whole) holds what was built, the Ideas list, the decisions pending and the known issues; entries up to 2026-11-06 are archived word for word in `docs/history/`.

---

## 7. The order things are done in

### The overall order
The original phases (deep space and spawn, flight, dust, the Replicator, the body, asteroids, machines, ships, the launch complex, the Starship milestone, ruined Earth and the Spire) are built. The order since 2026-11-05 is `docs/design/plans.md`, "Build order": held bodies; foundations (a per-tick ship history, the module stats split); G-force, click rewind on fast ships, smaller saves; **Fabricator step 3, then components and a reprice (current)**; blueprints and a projector, antenna reach, the Mag Clamp; block wear, the watch drone, oxygen; late items (drifting asteroids, lightning, the modular body, a jump drive); then a size class above the Mech. Black holes (three phases) were added on the owner's idea and are built. The survival route does not jump the queue (the owner's call).

### A session's start
Read `HANDOFF.md`'s "Where things stand" and "The owner's standing rules" only; then the design doc for the area, the skill for the task, and `docs/debug-commands.md` before any in-game check. `PROGRESS.md` is grepped, never read whole.

### One change, start to finish
1. Branch from the latest `origin/main` in a free worktree (`~/Projects/reclaimer-wNN`; the primary checkout stays detached at `main` and is never built in).
2. Write complete code: no placeholder logic (placeholder art is allowed and listed).
3. Unit tests for pure logic, and GameTests for anything that needs the game, including one per extension point.
4. Mutation-check each new test with `tools/fault.py` and read the failure.
5. Update in the same PR: the area's design doc, `docs/design/extension-points.md` for any new extension point, `docs/debug-commands.md` for any new debug tool, `docs/CC_PERIPHERALS.md` for any Lua function, the lang (by datagen, `./gradlew runData`), and a `docs/progress/<slug>.md` note with what was built, known issues, defaults taken and ideas.
6. Look at anything a player sees in the headless client (`tools/client-test/quick.sh`).
7. Land with `tools/ship.sh "subject" "title" body.md`, run in the background: it commits, merges `main`, moves the CI counter, runs `./gradlew fastTest` (about 5 s), then `tools/verify.sh` (checks chosen from what changed: build, both GameTest suites, `runData` when datagen is touched, tool tests when tools are touched; a docs-only change skips most), then `tools/land.sh`, which merges into `main` on the forge with the title and body in the merge commit, and ends with whether the full CI is due.
8. Run the full CI when the counter says so, on whichever machine is idle, and tell the other machine the result.
9. At the end of a session or phase, fold the progress notes in a docs PR (or `SHIP_FOLD=1` on the phase's last PR).

### An unattended stretch
The owner starts one with `/solo 8h` (or "go autonomous for 8 hours"), a user-level Claude Code mod:
- A **briefing** first: the AI asks everything it needs at once, with its default for each, then the clock starts.
- While the owner is away, questions are refused by the mod: the AI takes the safest reversible default, writes it on the Running page and in the progress note, and keeps working. Ideas go under "Ideas for the owner".
- When a turn ends with time left and nothing running, the mod tells the AI to carry on (twice at most without work, then a phone alert). Since 2026-11-15, when a turn that did work ends while a background job runs, it is told once to start the next item beside the job rather than wait (on the Omen, and on the T14 since its install the same day: see section 8 on mods drifting).
- **Fresh conversations:** past 200,000 tokens of context the AI finishes its step, the `handoff` mod writes a handoff document, and a new conversation continues from it. In the 2026-11-14/15 stretch this happened 51 times, about every 15 minutes.
- At the end: fold the notes, update `HANDOFF.md`, send a one-line report to the owner's phone (an ntfy-based `phone` mod), tell the T14, and give a final report with the Running page link and the ideas.

---

## 8. Tooling inventory

### Repository tools (`tools/`)
| Tool | What it does |
|---|---|
| `ship.sh` | Commit, merge `main`, move the CI counter, `fastTest`, `verify.sh`, `land.sh`, say whether the full CI is due. Refuses a commit with another author's address or a model name, and a squash that would undo recent work on `main`. |
| `verify.sh` / `verified.sh` / `land.sh` | The pre-merge checks, chosen from what changed; whether a commit has passed them; the merge onto the forge. |
| `heavy.sh` / `light.sh` | The machine-wide locks for heavy and light jobs. |
| `ci-local.sh` / `ci-lanes.sh` / `ci_due.py` | The full CI run locally (restart tests in two lanes); the merge counter and whether a merge makes the full CI due. |
| `gametest.sh` / `gametest-warm.sh` / `restart-test.sh` / `test-slots.sh` | Run a GameTest suite and kill the JVM after; keep a warm GameTest server and hot-swap changed methods; tests that span a server restart; how many servers may run at once. |
| `fault.py` | Mutation checks: break, run, read the failure, restore. |
| `progress_fold.py` | Fold `docs/progress/*.md` into `PROGRESS.md`. Takes no flags: any argument runs the real fold. |
| `mcsrc.sh` | Grep the decompiled Minecraft and NeoForge sources for a real signature instead of guessing. |
| `timed.sh` | A time limit with a JVM thread dump just before it, so a hang is diagnosable. |
| `progression.py`, `reachability.py`, `relic_templates.py`, `ponder_structures.py`, `datagen_cache.py` | Generated docs and data. |
| `bench.sh`, `bench-weekly.sh`, `bench_report.py` | A ship-cost performance bench against a baseline. |
| `client-test/quick.sh` and friends | The headless client (Xvfb + xdotool): start, screenshots, crops, photo mode, Ponder playback, GUI hit regions and overlaps, HUD sheets at eight GUI sizes, typed commands, clicks; JEI recipe screenshots. |
| `decision-page/build.py` | Build, extract and update decision pages; list which open rows are answered. |
| `test_*.py`, `test_*.sh` | Tests for the tools themselves (run by `verify.sh` when tools change). |

### Skills (`.claude/skills/`)
`verify` (checks before a push), `gametest` (writing, running and reading GameTests: harness, traps, restart tests, chunk tickets), `client-test` (the headless client), `new-block` (every step of adding a block), `decision-page`, `art` (placeholder and generated art, models through bbgeo, the art courier branch).

### User-level Claude Code mods (`~/.claude/mods`, outside the repository and not under version control)
`solo` (unattended stretches), `handoff` (handoff documents and fresh starts), `jobs` (background job tracking and phone alerts), `decisions` (decision page answers), `reclaimer-guard` (refuses: a git checkout under a running build, a second heavy job or one outside `heavy.sh`, a build in the primary checkout, a self-killing `pkill -f`, any GitHub call; warns on a hand edit of `PROGRESS.md`), `phone` (two-way messages over ntfy), `cache-warmth`, `fit` (what each plugin costs every session), `mod-manager`.

**The mods drift between machines.** Each machine has its own copy and nothing syncs them: on 2026-11-15 the T14's copies dated from 2026-11-07, and `~/Projects/claude_mods/` (a stale copy, the source of an early zip) exists only on the Omen. A changed mod is sent to the other machine as a patch over `SendMessage` and counts as installed only when that machine reports its test result, as `solo`'s `useWaits` was that day (20 of 20 tests on both).

### Test infrastructure worth knowing
- GameTests run on a dedicated server with a test player harness; batches, fixed X positions per test class, chunk tickets, a watchdog that ends a stuck server, `-PwithoutCC` to start without the optional ComputerCraft, `--chunk-saves` and `--chunk-delay` variants, and restart tests that save, stop, start and check.
- Lua programs the mod ships run in unit tests on CC: Tweaked's own Lua VM, and in GameTests on a real CC computer.
- Warm GameTest server: about 3 to 5 s per iteration against 16 to 30 s cold.
- The full CI takes about 15 to 16 minutes on the Omen (937 s on 2026-11-15) and about 35 to 36 minutes on the T14 (2,100 to 2,170 s lately; 2,167 s on `95bea0c3`).

### Machine facts
Worktrees `reclaimer-w2` to `w16`, `reclaimer-main`, `reclaimer-ci` and `ci2` sit beside the primary checkout. The shell is zsh, so long commands go in bash scripts. Git has no global identity; commits use the owner's handle and noreply address. A full backup bundle of the repository exists from the day GitHub suspended the account. `docs/machine.md` has the rest.

---

## 9. Where the time goes (measured, 2026-11-14/15 stretch)

Measured from the Omen's 51 session transcripts over the 15.5-hour stretch:

| Activity | Hours | Share |
|---|---|---|
| The model's own steps (4,638 calls; median 3.6 s to start, about 7 s with writing) | 9.4 | 61% |
| Idle, waiting on background jobs (`ship.sh` 0.9, full CI 0.5, client checks 0.3) | 1.9 | 12% |
| Handoffs between conversations (51, at about 200k tokens each) | 1.7 | 11% |
| Builds and tests in the foreground | 1.3 | 8% |
| Other (wait loops, git, hooks) | 1.2 | 8% |

- **About 52 model steps per merge.** Of 4,225 shell commands, 25% read files, 22% searched, 15% built, tested or shipped, 11% were git and 11% scripted edits. Rework was low: 95 `ship.sh` runs for 89 merges.
- **Context:** each conversation started at about 50k tokens (system prompt, `CLAUDE.md`, the memory index, the handoff) and reached 200k in about 15 minutes. Text tool output was about a third of the growth (about 50k tokens a conversation); the rest was the model's own output and per-turn text. Step latency did not grow with context size (5.0 s past 200k against 5.8 s at 100 to 150k); longer replies did (3 s under 500 output tokens, 17 s at 2,000 to 5,000).
- **Changes made on 2026-11-15 from this:** the `solo` mod now tells a turn that did work to start the next item beside a running background job (option `useWaits`); a standing rule in `HANDOFF.md` sets habits that keep output small; `quick.sh crop` and `build.py answered` help with both. Not changed (the owner's call): the 200k threshold for a fresh conversation, and the model's effort level (set to "xhigh", one below the most).

---

## 10. What an auditor might look at

These are honest open questions and risks as the authoring session sees them, not findings.

**Process**
- **Rule load.** `CLAUDE.md` is near its 17,000-character cap, `HANDOFF.md` has a dozen standing rules, five area rulebooks, six skills and many tools each with conventions. Is every rule still earning its cost? About 52 model steps per merge suggests a fixed per-PR overhead (progress note, design doc, docs lists, ship, Running row) worth measuring against the value of small PRs.
- **Documentation volume and drift.** `PROGRESS.md` is 1.6 MB; `docs/design/ships-and-stations.md` 181 KB; `plans.md` 122 KB; `extension-points.md` 92 KB. Sessions are told to read narrowly, which makes stale passages easy to miss. Several "known issues" in `PROGRESS.md` were found already fixed on 2026-11-15, because the fold only adds.
- **Knowledge outside the repository.** 92 memory files in the authoring machine's Claude Code memory folder hold answers, histories and lessons (some only there); the user-level mods that enforce rules (`reclaimer-guard`, `solo`) are not under version control. A second machine does not share either.
- **Local-only CI.** Merges are gated by tools on the same machine that wrote the code, trusting `verify.sh` and `verified.sh`; the full CI runs only every tenth code merge. A Forgejo Actions runner is an approved idea, not built.
- **AI-taken defaults.** Hundreds of defaults have been taken alone and later answered; most answers were "keep as built". Check whether the questions asked were the right ones, and whether design was effectively delegated through defaults.
- **Lore and player text** are partly written by the AI under the owner's answer of 2026-11-06, each line put to the owner on the Running page.

**Technical**
- **Sable dependency.** Required, closed to AI work by its policy, the source of precision problems (moves rounding by distance from the origin; a corrector compensates) and the suspect in unexplained JVM crashes in the Aeronautics suite. A replacement was discussed and not chosen.
- **Saved-data compatibility** is a strict rule (kept unknown ids, items kept whole) but there is no public release yet, so it has not met real old saves; restart tests are the main guard.
- **Client prediction and server validation** for flight, held bodies, fast ships (click rewind, a per-tick ship history) are the subtle parts; their invariants are in the area rulebooks and fuzz tests.
- **Balance** is largely placeholder (prices, energy numbers, many marked "placeholder"); nobody has playtested a survival run.
- **Test suite cost:** about 1,645 GameTests; the GameTest server's memory grows about 25 MB per test (a known issue); the main suite takes about 2.5 minutes, the full CI about 15.
- **Licences:** Jade (CC BY-NC-SA) and one Create addon (All Rights Reserved) constrain bundling; Modrinth's disclosure rule for AI-assisted projects applies at publishing.

---

## 11. Glossary

- **Omen / T14 / old PC:** the three machines (section 2).
- **Stretch:** an unattended period of work started with `/solo`.
- **Fresh conversation / handoff:** a new Claude Code conversation started from a handoff document when the context grows past 200k tokens.
- **Running page:** the Running Decisions page of defaults taken alone.
- **Fold:** `tools/progress_fold.py` merging `docs/progress/*.md` into `PROGRESS.md`.
- **Heavy job / light job:** jobs under `tools/heavy.sh`'s or `tools/light.sh`'s lock.
- **Fault check:** a mutation check with `tools/fault.py`.
- **Full CI:** `tools/ci-local.sh` on `main`.
- **Body, shell, frame, size class:** the player's modular body; a shell is a body the player can link into remotely and leave parked; Drone, Mech, Ship, Shuttle and Titan are size classes.
- **Vessel / ship / sub-level:** an Aeronautics physics body (Sable). Player text says "vessel".
- **Helm:** the block a vessel is piloted from.
- **Replicator / Fabricator:** the body's built-in crafting screen; a placed crafting block that can draw on linked storage and be driven by computers.
- **Dust kinds:** the four built-in cosmic dust kinds (a datapack registry, so packs can add more).

---

## 12. Where to start reading

1. `CLAUDE.md` (the rules and the map of `docs/design/`).
2. `HANDOFF.md`, "Where things stand" and "The owner's standing rules".
3. `docs/design/plans.md`: "Vision & lore", "Danger", "Build order", and the dated blocks of the owner's answers.
4. `docs/design/extension-points.md` and `docs/design/structure.md`.
5. The design doc and area `CLAUDE.md` of whatever you audit (`CLAUDE.md`, "Design docs", says which).
6. `docs/testing.md`, `docs/machine.md`, `docs/toolchain.md`, `docs/debug-commands.md`.
7. `tools/ship.sh`, `tools/verify.sh`, `tools/land.sh`, `tools/ci_due.py` for the merge path.
8. `git log --first-parent origin/main`: every merge's title and body is a PR description, and each carries the session that made it.

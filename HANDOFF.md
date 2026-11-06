# Handoff notes

How to pick up Void Reclaimer work in a new session. Read `CLAUDE.md` first: it holds the project rules and an index of `docs/design/`, where the settled design decisions and extension points live. `PROGRESS.md` holds what is done, the decisions waiting on the owner and the known issues; read only the part you need (`CLAUDE.md`, "New session?"). This file covers where things stand, what comes next and the owner's standing instructions, and nothing else (the owner's rule of 2026-11-06, `CLAUDE.md` "Where text goes"). The working tricks moved into skills and docs: see the end.

Last updated 2026-11-06.

## Where things stand (2026-11-06): read this first
**The current track is the ship layer** (`src/main/java/com/voidreclaimer/ship/motion`, with its own `CLAUDE.md`): our own code on Sable's public API, never Sable's code, approved by the owner on 2026-11-05 ("build 1-7"). On `main`: ship history (`ShipHistory`), the precision corrector, keeping slow ships moving, the speed limit (200 b/s) with the sweep (`ShipSweeper`, its pure stop rules in `ShipStops`), `debug sweep`, and the ship hit event for addons (`ShipHitEvent`). The design is in `docs/design/ships-and-stations.md`, "The ship layer"; each PR's note is a `docs/progress/ship-*.md` (or in `PROGRESS.md` once folded).

**Next, in the owner's order:**
1. The rest of the owner's ship events page: came to rest, a per-ship speed limit, and a public read of ship history (`api.ship`); then crashes over 150 b/s break more blocks, and dust clouds slow ships. These were written on 2026-11-05 and wait to land on their own branches; the latest file in `.claude/handoffs/` names them.
2. **The Station Anchor:** it assembles a small station of up to 2,000 blocks and holds it exactly still, with a switch to drift; Replicator speed 1.5 near it; the First Structure milestone, at a placeholder price; anchored and let-go events. Its power is answered (https://claude.ai/artifact/So9v44edZemvfr7VSExQoc, db collection `answers`): FE, like the Gravity Generator. It holds only with charge, and empty means it drifts. A small upkeep always, and more over 2,000 blocks. Its screen and a chat line warn before the reserve runs out. A hit costs by its energy; the ship is pushed by what the reserve couldn't pay, then it holds again, and it holds again on its own once it has charge.
3. Debug readouts.
4. The extras: a Helm switch for empty-ship dampeners (on by default), the Mag Clamp locking onto asteroids, ships and wrecks, a HUD warning past the safe distance, Artificial Mass and big asteroids pulling ships a little (in config), and waking a ship when a body lands or walks on it.
5. Then the build order of 2026-11-05 (`docs/design/plans.md`, "Build order"): held bodies from Phase 2.2, paused behind the ship layer, then the foundations, the materials and the rest. The owner's component, wear and G-force answers are in `docs/design/plans.md` too.

What was built before the ship layer, and the state on 2026-10-31 and 2026-11-02: `docs/history.md`. What is built in an area: its design doc.

## The owner's standing rules
- **New features:** ask the open design questions, then give a file list, then wait for a go. **More than 3 questions go on a decisions page** (the owner, 2026-11-06): each with checkbox examples to pick from and a notes box, answers in the page's db, read with `ArtifactData`. 3 or fewer go through the AskUserQuestion tool (recommended option first). Bug fixes and root-cause fixes of flaky tests go straight to a PR. For an unattended stretch the owner says so; then take the safest reversible default for every open design choice and record it under "Decisions pending (for the owner)" in `PROGRESS.md`.
- **Small PRs:** one change each, a few files, branched from the latest `main`, never pushed to `main`, never stacked. Merge your own branch once `tools/verify.sh` passes (`tools/ship.sh`, or `tools/land.sh BRANCH "title" body.md`), then run `tools/ci-local.sh` on `main`: the forge has no CI runner yet. Delete the branch after the merge so the remote stays at `main` plus the parked branches below. If the auto-mode classifier blocks something, say so and stop; never work around it.
- **Before every merge:** `tools/verify.sh` (the `verify` skill). It runs `./gradlew build`, both GameTest suites, `./gradlew runData` when datagen is touched (commit `src/generated`) and the tool tests when tools are touched. Client, test, tool and docs changes skip the GameTests; those run on `main` after the merge. Nothing but `tools/verify.sh` runs on a branch. The full set runs on `main` (`tools/ci-local.sh`), and a red `main` is the next thing to fix.
- **Stacks of branches (owner, 2026-11-01):** run the full `tools/verify.sh all` on the top branch of a stack, with every branch below merged in. Do not run it again for each branch below. A branch that gets its own new code still gets its own check.
- **Tests:** every feature adds unit tests and GameTests. Mutation-check each new test with `tools/fault.py`, which breaks the feature, reads the failure and puts the code back. A flaky test gets a root-cause fix, never a skip or a rerun.
- **Every new block or item with state or actions gets a CC: Tweaked peripheral** in the same PR (`docs/design/ships-and-stations.md`, the `new-block` skill).
- **Docs:** every PR adds its own `docs/progress/<slug>.md` (never edit `PROGRESS.md` in a feature PR: that was the main source of merge conflicts); `CLAUDE.md` and this file change in the same PR only when a rule, a decision or a trick does. At the end of a session, fold the files with `python3 tools/progress_fold.py` in a docs-only PR. No model names in commits, PRs or code. Name the phase in the commit message.
- **Speak up (`CLAUDE.md` rule 10):** the owner wants a collaborator. Bring up debug tools and recommendations whenever you see them, for your own work and through any agent you spawn. In an unattended stretch, collect them under "Ideas for the owner" in `PROGRESS.md` and raise them at the end.
- **Agents:** the Opus reviewer agent (`.claude/agents/reviewer.md`) only for risky gameplay, saved data, networking or extension-point changes; other agents only when they save real time (a council on a stuck bug, parallel independent work).
- **Waiting on the owner (do not decide alone):**
  - Everything under "Decisions pending (for the owner)" at the top of `PROGRESS.md`: the unattended defaults of hover flight, the Cloud Siphon's power numbers, the RCS block, the Helm, Earth's wind, the stations, the docking clamp, the portal crossing, the launch complex, the renderer and the helper drones.
  - Hazards: the level of danger is settled (`docs/design/plans.md`, "Danger"), but each hazard needs its own interview before it is built.
  - The owner has no time to playtest: do not wait for feedback, but list what to look at.
- **Retro Diffusion:** no RD tool has run against the real service: that needs the owner's key in `$RD_API_KEY`; never ask for it, store it or print it.

## Where the rest went (2026-11-06)
- This machine (Java, the forge, worktrees, test slots, JVM crashes, the start-up race) and the Create Aeronautics spike: `docs/machine.md`.
- Commands and GameTests: the `gametest` skill (`.claude/skills/gametest/SKILL.md`).
- In-game client checks, the test client's helper commands, photo mode as a diagnostic and JEI recipe screenshots: the `client-test` skill.
- Placeholder art and the art workflow: the `art` skill.
- The state on 2026-10-31 and 2026-11-02, with what was built by then and seen in a client: `docs/history.md`. Its machines line went to `docs/machine.md`, and its fault-check lesson to `docs/testing.md`.

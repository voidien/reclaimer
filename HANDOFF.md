# Handoff notes

The current state of Void Reclaimer, and nothing else (the owner, 2026-11-28): what comes next, what waits on the owner, the owner's pages and the last full CI. Read `CLAUDE.md` first: it holds the project rules, the owner's standing rules and an index of `docs/design/`. What is finished is in `PROGRESS.md` (read only the part you need; `CLAUDE.md`, "New session?"); a PR's note and the fold put it there, never this file.

Last updated 2026-12-24.

## Where things stand (2026-12-03): read this first
**Next.** The build order is built through its last step (`docs/design/plans.md`, "Build order"; what was built, step by step: `PROGRESS.md`, "HANDOFF.md's finished history").
**Next is the UI redo (the owner, 2026-12-02):** the whole UI, aligned with Space Engineers; the answers, the plan and its open rows: `docs/design/ui.md`, "Redo (2026-12)". Built in that plan's order through the Body tab (2026-12-03): every machine on the standard, the Fabricator, the body's inventory panes and the Body tab's titles. The Control Panel's 64 PRs (the plan: `~/Projects/reclaimer-audit/control-panel-plan-1203/cp-plan-final.json`), the Dyson plan and vanilla kit 3 are all built (2026-12-10); older approved ideas: `docs/approved-ideas.md`. Still under way: the known-issues sweep of `docs/known-issues.md` (asked 2026-11-22; worst for a player first, one branch per issue; most of what is left is accepted, waits on the owner or is the T14's: CC: Tweaked, Machines and materials and Earth; the design questions among them are Running-page rows).

**The Next list:**
- **The multiplayer play test (the owner, 2026-12-12/13):** what to check is `docs/PLAYTEST.md` §9d, what to send §10. Every game records (`-Dvoid_reclaimer.record=true`); each player's `/vrclient record bundle` and the server's `debug record bundle` zips: the `playtest-triage` skill. Its pack, from 4568fdedc (12-24, with the owner's patched Sable and CC): `~/Projects/reclaimer-audit/solo-1212c/pack-1213/` (`void-reclaimer-0.1.0-4568fde.zip`; `server/`). Every player needs this pack (protocol 26; rebuilt by `solo-1213b/pack-final.sh`).
- **The server (the owner, 12-24):** a fresh world for two players on this PC. The server folder is `~/void-reclaimer-server` (`tools/pack/server_home.py`, hourly backups; a newer pack: `update`). The owner accepts the EULA, starts it and switches on WireGuard (`docs/PLAYTEST.md`, section 9g); an agent never does. It holds the pack of 44d13c6f0 (4568fdedc: row n1224f-q-server-pack); the long run was on 89f810d6c (`docs/progress/wrap-1223f.md`).
- **Parked (the owner, 12-15):** `orbit-log` (w87; a Later). Wait for a go: the camera benchmark, the scene export (rows `n1215m-cam-*`, `-exp-*`, answered).
- Levelling a held body with a block waits on the owner's own flight (held bodies 6.2 is built).
- `docs/approved-ideas.md`, "Build it", holds i089 (a frame-rate look on the owner's own machine), i036 (art for the globes) and the T14's CC items. i021 and the turn-chain fuzz stay there with the owner's answers to build nothing for now (11-16, 11-20); i144 and i112 are built as far as they fit.
- Perf asks (12-01, 12-02), left: `n1202b-perf-body-host-render` (Later; `docs/history/handoff-built-2026-12-12.md`).
- **Hulls (the owner, 12-22):** shapes, covers, carving and a new First Ship are in main. **The look is settled: andesite and brass, all art drawn by code, no Retro Diffusion** (`docs/design/art.md`).
- **New models (12-22):** made with the model kit (`tools/art/models`), "all the good ones in"; the owner ticks any to take out or change: https://claude.ai/artifact/PmRz9nULfmnyZFqjwAK5j1.
- **Exploration (12-19):** `docs/design/world-and-dust.md`, "Exploration: discoveries", built through item 11 (12-20); item 12 (signals, ruins) waits on the owner reading the drafts (`n1219d-q-discovery-log-text`).
- **Logistics (the owner, 12-21: more automation, an endgame with no hand-grinding):** dust is a Create fluid (one fluid, its kind a component); drones ferry fluid; Station Cores keep their drones' chunks loaded (miners too); our fluids pour into the world (blocks, touch effects, gases shimmer, dust pools keep their kind). Its rows were answered 12-22 (any field flows, a Dust Bucket).
- **The CC `assist` program** is built (through 27e2e597e) but untried on the real API: that needs the owner's own key.
- **The full CI runs on the GitHub mirror** (the owner, 2026-12-09), not on the T14 or the Omen: `python3 tools/ci_gh.py` reads it (`docs/testing.md`, "CI"). The T14's last work before then: `docs/history/handoff-built-2026-12-03.md`.

**The full mod review of 2026-11-06** (https://claude.ai/artifact/37fKWDEtjot1uaKyD2A4es; its calls: https://claude.ai/artifact/NRVwQp1Q4or8ceYdKQ6SRM): what is left of it is helper drones on ships and across dimensions, the T14's by the owner's audit answer.

**The owner's pages:** every default taken alone gets a row on the Running Decisions page, https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs (open rows grouped by topic). The audit of 2026-11-13 and its 13 answers: https://claude.ai/artifact/STtBuAoXGUd5GqvSmh1bFf. The Next Stretch Calls of 2026-11-16 and their 21 answers: https://claude.ai/artifact/2PV6mJoXsAiJyLqMb46gb6.

**Playable?** Yes: a survival run in a client went from the Mech to the Starship (2026-11-22), on to the first Dyson launch and a belt line (2026-11-23), and through to Earth and a restored sector, in ten legs (again on 12-20, new world to the Climate Shield; a drone farm 12-21: `~/Projects/reclaimer-audit/playthrough-1220/log.md`), with machines set by command in places and some items given. What was played and what was given, leg by leg: `PROGRESS.md`, "HANDOFF.md's finished history", and the playtest entries it names; what was never played: `docs/known-issues.md`.

**The wikis** (the CC wiki, Reclaimer's Handbook) are rebuilt at a stretch's end: `docs/wiki/README.md`, "Publish".

**Full CI** last ran green on b283fbe4d (2026-12-24, on GitHub Actions, 2133 s: batch order seed 2994994148; run 51672757451). When it runs, who runs it: `docs/testing.md`, "CI". Merges since, read from git: `python3 tools/ci_due.py --status`.

What is built in an area: its design doc; older states: `docs/history.md`, `git show 17ac0bc0:HANDOFF.md`.

## Waiting on the owner (do not decide alone)
- **Swap the agents to their own Forgejo user** (row `n1128c-forge-agent-user` on the Running Decisions page; the five steps: `docs/machine.md`). Open until the owner has done it: name it in every close.
- **The open rows on the owner's pages** are the questions (owner, 2026-11-13): the Running Decisions page above, and the 11-30 audit page while it has open rows (https://claude.ai/artifact/Mrz4mZH6uvA3py87zA8MiC). `PROGRESS.md`'s "Decisions pending" keeps the bullets of rows not yet answered; the old unattended defaults it once listed (hover flight, the RCS block, Earth's wind and the rest) were accepted and moved to `docs/history/decisions-accepted.md` on 2026-11-08.
- **A report is owed:** the away-work terms end on 2026-12-05 (`CLAUDE.md`, the owner's standing rules).
- Hazards: the level of danger is settled (`docs/design/plans.md`, "Danger"), but each hazard needs its own interview before it is built.
- The owner has no time to playtest: do not wait for feedback, but list what to look at.

## Where the rest went (2026-11-06)
- This machine (Java, the forge, worktrees, test slots, JVM crashes, the start-up race) and the Create Aeronautics spike: `docs/machine.md`.
- Commands and GameTests: the `gametest` skill (`.claude/skills/gametest/SKILL.md`).
- In-game client checks, the test client's helper commands, photo mode as a diagnostic and JEI recipe screenshots: the `client-test` skill.
- Placeholder art and the art workflow: the `art` skill.
- The state on 2026-10-31 and 2026-11-02, with what was built by then and seen in a client: `docs/history.md`. Its machines line went to `docs/machine.md`, and its fault-check lesson to `docs/testing.md`.

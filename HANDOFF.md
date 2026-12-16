# Handoff notes

The current state of Void Reclaimer, and nothing else (the owner, 2026-11-28): what comes next, what waits on the owner, the owner's pages and the last full CI. Read `CLAUDE.md` first: it holds the project rules, the owner's standing rules and an index of `docs/design/`. What is finished is in `PROGRESS.md` (read only the part you need; `CLAUDE.md`, "New session?"); a PR's note and the fold put it there, never this file.

Last updated 2026-12-15.

## Where things stand (2026-12-03): read this first
**Next.** The build order is built through its last step (`docs/design/plans.md`, "Build order"; what was built, step by step: `PROGRESS.md`, "HANDOFF.md's finished history").
**Next is the UI redo (the owner, 2026-12-02):** the whole UI, aligned with Space Engineers; the answers, the plan and its open rows: `docs/design/ui.md`, "Redo (2026-12)". Built in that plan's order through the Body tab (2026-12-03): every machine on the standard, the Fabricator, the body's inventory panes and the Body tab's titles. The Control Panel's 64 PRs (the plan: `~/Projects/reclaimer-audit/control-panel-plan-1203/cp-plan-final.json`), the Dyson plan and vanilla kit 3 are all built (2026-12-10); older approved ideas: `docs/approved-ideas.md`. Agents run on the tiered rule (`docs/agent-tiers.md`; trial ended 2026-12-05). Black holes Phases 4 to 6 are built (`docs/history/handoff-built-2026-12-03.md`). Still under way: the known-issues sweep of `docs/known-issues.md` (asked 2026-11-22; under way since the stretch of 2026-11-28, worst for a player first, one branch per issue: what is left is that list, by area, and by the stretch of 2026-11-28 to 29 most of it is accepted, waits on the owner or is in the T14's lane; the issues that are really design questions are rows on the Running page, and the T14 takes CC: Tweaked, Machines and materials and Earth).

**The Next list:**
- **The multiplayer play test (the owner, 2026-12-12/13):** what to check is `docs/PLAYTEST.md` §9d, what to send §10. Every game records (`-Dvoid_reclaimer.record=true`); each player's `/vrclient record bundle` and the server's `debug record bundle` zips: the `playtest-triage` skill. Its pack, from ab9a643b1: `~/Projects/reclaimer-audit/solo-1212c/pack-1213/` (zips `void-reclaimer-0.1.0-ab9a643*.zip`, `-cc` with CC; `server/`). Every player needs this pack (protocol 15).
- **Next (the owner, 12-15): the parked branches:** (1) `join-on-moving-deck` (w82): split off `hold-login-load`, the reviewer agent (it sends a world place, which `space/hold/CLAUDE.md` rules out), verify, land; (2) `hold-login-load` (w59; known issue `login-aboard-moved-vessel`): a seated pilot's seat must follow a later jump, then `mp.sh`; (3) `orbit-log` (w87; a Later). Wait for a go: the camera benchmark, the scene export (rows `n1215m-cam-*`, `-exp-*`, answered).
- Levelling a held body with a block waits on the owner's own flight (held bodies 6.2 is built).
- `docs/approved-ideas.md`, "Build it", holds i089 (a frame-rate look on the owner's own machine), i036 (art for the globes) and the T14's CC items. i021 and the turn-chain fuzz stay there with the owner's answers to build nothing for now (11-16, 11-20); i144 and i112 are built as far as they fit.
- The owner's perf asks of 2026-12-01 and 12-02 are built; left: `n1202b-perf-body-host-render` (Later; `docs/history/handoff-built-2026-12-12.md`).
- **A guest back aboard an orbiting vessel (2026-12-12):** built through `rejoin-dampener-frame`; left: `rejoin-carried-drift-out`, `rejoin-hovering-guest-left` and the row n1212c-q-carried-deck-after-steer (state: `docs/history/handoff-built-2026-12-12.md`).
- **The display scene API (the owner, 2026-12-15):** the Mk II's `ar` global became one `display` API over monitors, Holo Projectors, the 2D HUD and the Mk II's AR; all 17 calls answered (https://claude.ai/artifact/BHeUixwEGwLvmxtFed9DaT); the design and the PR order: `docs/design/ui.md`, "Display scene API". Built through `ar-render-cache` (ui.md's Built paragraphs). Next: w13 branch `display-events-world` (reviewed, fixed; needs client look), `display-mirror`, `ar-ghosts`, `ar-debug`.
- **The CC `assist` program** is built (through 27e2e597e) but untried on the real API: that needs the owner's own key.
- **The full CI runs on the GitHub mirror** (the owner, 2026-12-09), not on the T14 or the Omen: `python3 tools/ci_gh.py` reads it (`docs/testing.md`, "CI"). The T14's last work before then: `docs/history/handoff-built-2026-12-03.md`.

**The full mod review of 2026-11-06** (https://claude.ai/artifact/37fKWDEtjot1uaKyD2A4es; its calls: https://claude.ai/artifact/NRVwQp1Q4or8ceYdKQ6SRM): what is left of it is helper drones on ships and across dimensions, the T14's by the owner's audit answer.

**The owner's pages:** every default taken alone gets a row on the Running Decisions page, https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs (open rows grouped by topic). The audit of 2026-11-13 and its 13 answers: https://claude.ai/artifact/STtBuAoXGUd5GqvSmh1bFf. The Next Stretch Calls of 2026-11-16 and their 21 answers: https://claude.ai/artifact/2PV6mJoXsAiJyLqMb46gb6.

**Playable?** Yes: a survival run in a client went from the Mech to the Starship (2026-11-22), on to the first Dyson launch and a belt line (2026-11-23), and through to Earth and a restored sector, in ten legs, with machines set by command in places and some items given. What was played and what was given, leg by leg: `PROGRESS.md`, "HANDOFF.md's finished history", and the playtest entries it names; what was never played: `docs/known-issues.md`.

**The wikis** (the CC wiki, Reclaimer's Handbook) are rebuilt at a stretch's end: `docs/wiki/README.md`, "Publish".

**Full CI** last ran green on 7c835fd09 (2026-12-15, on GitHub Actions, 1463 s: batch order seed 2088984528; run 49692201949). How and when: `docs/testing.md`, "CI". The count of game-code merges since is read from git, never written here: `python3 tools/ci_due.py --status`.

What was built before the ship layer, and the state on 2026-10-31 and 2026-11-02: `docs/history.md`. What is built in an area: its design doc. The state of 2026-11-08 this replaced: `git show 17ac0bc0:HANDOFF.md`.

## Waiting on the owner (do not decide alone)
- **Swap the agents to their own Forgejo user** (row `n1128c-forge-agent-user` on the Running Decisions page; the five steps: `docs/machine.md`). Open until the owner has done it: name it in every close.
- **The open rows on the owner's pages** are the questions (owner, 2026-11-13): the Running Decisions page above, and the 11-30 audit page while it has open rows (https://claude.ai/artifact/Mrz4mZH6uvA3py87zA8MiC). `PROGRESS.md`'s "Decisions pending" keeps the bullets of rows not yet answered; the old unattended defaults it once listed (hover flight, the RCS block, Earth's wind and the rest) were accepted and moved to `docs/history/decisions-accepted.md` on 2026-11-08.
- **A report is owed:** the away-work terms end on 2026-12-05 (`CLAUDE.md`, the owner's standing rules). The decide-and-log trial was reported on 2026-12-04 and the rule stays, widened.
- Hazards: the level of danger is settled (`docs/design/plans.md`, "Danger"), but each hazard needs its own interview before it is built.
- The owner has no time to playtest: do not wait for feedback, but list what to look at.

## Where the rest went (2026-11-06)
- This machine (Java, the forge, worktrees, test slots, JVM crashes, the start-up race) and the Create Aeronautics spike: `docs/machine.md`.
- Commands and GameTests: the `gametest` skill (`.claude/skills/gametest/SKILL.md`).
- In-game client checks, the test client's helper commands, photo mode as a diagnostic and JEI recipe screenshots: the `client-test` skill.
- Placeholder art and the art workflow: the `art` skill.
- The state on 2026-10-31 and 2026-11-02, with what was built by then and seen in a client: `docs/history.md`. Its machines line went to `docs/machine.md`, and its fault-check lesson to `docs/testing.md`.

# Handoff notes

The current state of Void Reclaimer, and nothing else (the owner, 2026-11-28): what comes next, what waits on the owner, the owner's pages and the last full CI. Read `CLAUDE.md` first: it holds the project rules, the owner's standing rules and an index of `docs/design/`. What is finished is in `PROGRESS.md` (read only the part you need; `CLAUDE.md`, "New session?"); a PR's note and the fold put it there, never this file.

Last updated 2026-11-28.

## Where things stand (2026-11-28): read this first
**Next.** The build order is built through its last step (`docs/design/plans.md`, "Build order"; what was built, step by step: `PROGRESS.md`, "HANDOFF.md's finished history").
What comes next is the owner's to place. Planned and waiting: black holes Phases 4 to 6 (`docs/design/plans.md`, "Black holes"; the owner's "not this stretch" of 2026-11-22 and 23), and the known-issues sweep of `docs/known-issues.md` (asked 2026-11-22, not started). Until then each stretch's briefing sets the work: on 2026-11-22 and 23 a survival playtest (below), with small fixes from it and the Running page's answers; on 2026-11-24 the first hours again.

**The Next list:**
- **Find which use leaves a stale block change behind (the owner, 2026-11-27):** some use of an item changes a block and does not succeed, and NeoForge tells that change in front of the next placing (`docs/known-issues.md`, "Tests and tools"; `far-screens-multi-place` fixed what it misled). In `tools/gametest.sh --shuffle 6 main` the changes were a ship's Helm top going to void air; a log line in `FarScreenPlaces.onPlaced` for a multi-block event shows them. If it is one of our own items or blocks, it is fixed as its own bug.
- **Two-lane verify with memory caps, a later idea (the owner, 2026-11-28):** the main suite in two lanes beside Aeronautics made a verify's GameTest part about 55 s faster on the Omen (a mean of 253 s against 311 s, over six and seven runs) and left 2.6 GB of memory free, so it was not adopted (`docs/testing.md`, "CI"). With each server's memory capped it might fit. Keep this line only until `python3 tools/run_log.py read --tool verify` shows that the gate's time matters; then measure, or drop it.
- Levelling a held body with a block waits on the owner's own flight (held bodies 6.2 is built).
- `docs/approved-ideas.md`, "Build it", holds only i066, i089, i021 and the T14's CC items.
- **While the T14 is down** the Omen takes its lane (`CLAUDE.md`, the owner's standing rules, "The T14"): CC item 11's programs. **The T14's first start (owner, 2026-11-28):** run `tools/install-mods.sh`, restart Claude Code, then start. Its old mods cannot refuse a stretch; the new solo mod does while `tools/install-mods.sh --check` fails. This sentence goes once it has.

**The full mod review of 2026-11-06** (https://claude.ai/artifact/37fKWDEtjot1uaKyD2A4es; its calls: https://claude.ai/artifact/NRVwQp1Q4or8ceYdKQ6SRM): what is left of it is helper drones on ships and across dimensions, the T14's by the owner's audit answer.

**The owner's pages:** every default taken alone gets a row on the Running Decisions page, https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs (open rows grouped by topic). The audit of 2026-11-13 and its 13 answers: https://claude.ai/artifact/STtBuAoXGUd5GqvSmh1bFf. The Next Stretch Calls of 2026-11-16 and their 21 answers: https://claude.ai/artifact/2PV6mJoXsAiJyLqMb46gb6.

**Playable?** Yes: a survival run in a client went from the Mech to the Starship (2026-11-22), on to the first Dyson launch and a belt line (2026-11-23), and through to Earth and a restored sector, in ten legs, with machines set by command in places and some items given. What was played and what was given, leg by leg: `PROGRESS.md`, "HANDOFF.md's finished history", and the playtest entries it names; what was never played: `docs/known-issues.md`.

**Full CI** last ran green on cf982c205 (2026-11-28, on the Omen, 1195 s: batch order seed 460456605; alone, memory sampled). When it runs, who runs it, how the count moves and the record of runs: `docs/testing.md`, "CI". The count of game-code merges since is read from git, never written here: `python3 tools/ci_due.py --status`.

What was built before the ship layer, and the state on 2026-10-31 and 2026-11-02: `docs/history.md`. What is built in an area: its design doc. The state of 2026-11-08 this replaced: `git show 17ac0bc0:HANDOFF.md`.

## Waiting on the owner (do not decide alone)
- **Swap the agents to their own Forgejo user** (row `n1128c-forge-agent-user` on the Running Decisions page; the five steps: `docs/machine.md`). Open until the owner has done it: name it in every close.
- Everything under "Decisions pending (for the owner)" at the top of `PROGRESS.md`: the unattended defaults of hover flight, the Cloud Siphon's power numbers, the RCS block, the Helm, Earth's wind, the stations, the docking clamp, the portal crossing, the launch complex, the renderer and the helper drones.
- Hazards: the level of danger is settled (`docs/design/plans.md`, "Danger"), but each hazard needs its own interview before it is built.
- The owner has no time to playtest: do not wait for feedback, but list what to look at.

## Where the rest went (2026-11-06)
- This machine (Java, the forge, worktrees, test slots, JVM crashes, the start-up race) and the Create Aeronautics spike: `docs/machine.md`.
- Commands and GameTests: the `gametest` skill (`.claude/skills/gametest/SKILL.md`).
- In-game client checks, the test client's helper commands, photo mode as a diagnostic and JEI recipe screenshots: the `client-test` skill.
- Placeholder art and the art workflow: the `art` skill.
- The state on 2026-10-31 and 2026-11-02, with what was built by then and seen in a client: `docs/history.md`. Its machines line went to `docs/machine.md`, and its fault-check lesson to `docs/testing.md`.

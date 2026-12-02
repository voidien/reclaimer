# Handoff notes

The current state of Void Reclaimer, and nothing else (the owner, 2026-11-28): what comes next, what waits on the owner, the owner's pages and the last full CI. Read `CLAUDE.md` first: it holds the project rules, the owner's standing rules and an index of `docs/design/`. What is finished is in `PROGRESS.md` (read only the part you need; `CLAUDE.md`, "New session?"); a PR's note and the fold put it there, never this file.

Last updated 2026-12-01.

## Where things stand (2026-12-01): read this first
**Next.** The build order is built through its last step (`docs/design/plans.md`, "Build order"; what was built, step by step: `PROGRESS.md`, "HANDOFF.md's finished history").
What comes next is the owner's to place. Black holes Phases 4 to 6 are built: the look (the stretch of 2026-11-28 to 29), the orbit catch-up, its switch `ships.catchUpOrbits` now on (the stretch of 2026-11-29 to 30), and the Matter Extractor with Exotic Matter (the same stretch, on the recommended defaults: its numbers are question rows `n1130a-bh6-*` on the Running Decisions page). Still under way: the known-issues sweep of `docs/known-issues.md` (asked 2026-11-22; under way since the stretch of 2026-11-28, worst for a player first, one branch per issue: what is left is that list, by area, and by the stretch of 2026-11-28 to 29 most of it is accepted, waits on the owner or is in the T14's lane; the issues that are really design questions are rows on the Running page, and the T14 takes CC: Tweaked, Machines and materials and Earth). Until then each stretch's briefing sets the work: on 2026-11-22 and 23 a survival playtest (below), with small fixes from it and the Running page's answers; on 2026-11-24 the first hours again.

**The Next list:**
- Levelling a held body with a block waits on the owner's own flight (held bodies 6.2 is built).
- `docs/approved-ideas.md`, "Build it", holds i089 (a frame-rate look on the owner's own machine), i036 (art for the globes) and the T14's CC items. i021 and the turn-chain fuzz stay there with the owner's answers to build nothing for now (11-16, 11-20); i144 and i112 are built as far as they fit.
- **A LAN look owed (the stretch of 2026-11-30):** an orbit catch-up sends every player it carries the hull's change of speed (`AddSpeedPayload`, bh5-catchup-kick). What it rested on is now settled: Sable does not carry a flyer with a vessel, measured in the test client (2026-11-30b, `docs/design/ships-and-stations.md`, "The ship layer"), its hook on the client's teleport handler sets no speed, and a move the server makes of a flying player no longer reads as G-force on their client (client-teleport-no-g). What is left is to see a real catch-up's kick in a client, best a LAN guest's (known issue bh5-catchup-on): `debug flight`'s added-speed line against the photo facts' `Client: added speed`.
- **The owner's perf asks of 2026-12-01 are built**, with that evening's answers (105 of the Running page's 107 rows; two changed: the energy cache built, a crossing crew's view turned) and nine debug tools asked for in chat: `/vrclient framecost`, seven perf scenes (`scene perf_*`), the orbit scene aboard, parked big bodies at rest, the station count (about 3x faster) and the tick and frame fixes (`docs/debug-commands.md`). The energy cache measured no gain: its case, a panel beside a block that takes energy, has no bench yet (`n1201d-bench-energy-receivers`). Not landed at the close, each on its branch: tickcost-held-jump, framecost-more, held-rest-readout, heavy-queue-lines, fault-full-line and debug-randomtick, holo-ship-unsorted, rotor-flywheel-visuals and blueprint-gone-core-skip, each to land in a top once checked. Client looks owed (`client-test` skill): the L115 portal holding line, `scene orbit aboard 30`, "EDGE 0 b" (`/vrphoto blackhole 10 24`), a takeover on `scene orbit shell`, a wake onto a level moving deck. Left: the held client tick (about 2.8 ms with eight parked bodies, `n1201e-perf-held-client-tick`); known issues shell-takeover-on-deck and -2.
- **While the T14 is down** the Omen takes its lane (`CLAUDE.md`, the owner's standing rules, "The T14"): CC item 11's programs. The Omen's last two, `share` and `stock` (the ninth and tenth broken found scripts, 2026-11-30 and 12-01), were not seen in a client: the T14 checks it when it is back.

**The full mod review of 2026-11-06** (https://claude.ai/artifact/37fKWDEtjot1uaKyD2A4es; its calls: https://claude.ai/artifact/NRVwQp1Q4or8ceYdKQ6SRM): what is left of it is helper drones on ships and across dimensions, the T14's by the owner's audit answer.

**The owner's pages:** every default taken alone gets a row on the Running Decisions page, https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs (open rows grouped by topic). The audit of 2026-11-13 and its 13 answers: https://claude.ai/artifact/STtBuAoXGUd5GqvSmh1bFf. The Next Stretch Calls of 2026-11-16 and their 21 answers: https://claude.ai/artifact/2PV6mJoXsAiJyLqMb46gb6.

**Playable?** Yes: a survival run in a client went from the Mech to the Starship (2026-11-22), on to the first Dyson launch and a belt line (2026-11-23), and through to Earth and a restored sector, in ten legs, with machines set by command in places and some items given. What was played and what was given, leg by leg: `PROGRESS.md`, "HANDOFF.md's finished history", and the playtest entries it names; what was never played: `docs/known-issues.md`.

**Full CI** last ran green on e08bc4509 (2026-12-02, on Omen, 1307 s: batch order seed 361155080; the rerun in the red run's order (seed 361155080) after the two fixes of the red runs on b6c6f2bc2 and 8cc1c9c97; it covers proto-chunk-sections (cf203a0cd) and L124's restart pairs). When it runs, who runs it, how the count moves and the record of runs: `docs/testing.md`, "CI". The count of game-code merges since is read from git, never written here: `python3 tools/ci_due.py --status`.

What was built before the ship layer, and the state on 2026-10-31 and 2026-11-02: `docs/history.md`. What is built in an area: its design doc. The state of 2026-11-08 this replaced: `git show 17ac0bc0:HANDOFF.md`.

## Waiting on the owner (do not decide alone)
- **Swap the agents to their own Forgejo user** (row `n1128c-forge-agent-user` on the Running Decisions page; the five steps: `docs/machine.md`). Open until the owner has done it: name it in every close.
- **The open rows on the owner's pages** are the questions (owner, 2026-11-13): the Running Decisions page above, and the 11-30 audit page while it has open rows (https://claude.ai/artifact/Mrz4mZH6uvA3py87zA8MiC). `PROGRESS.md`'s "Decisions pending" keeps the bullets of rows not yet answered; the old unattended defaults it once listed (hover flight, the RCS block, Earth's wind and the rest) were accepted and moved to `docs/history/decisions-accepted.md` on 2026-11-08.
- **Two reports are owed:** the decide-and-log trial ends on 2026-12-04 (how many rows were logged and undone, by kind, and whether the rule stays), and the away-work terms end on 2026-12-05 (`CLAUDE.md`, the owner's standing rules).
- Hazards: the level of danger is settled (`docs/design/plans.md`, "Danger"), but each hazard needs its own interview before it is built.
- The owner has no time to playtest: do not wait for feedback, but list what to look at.

## Where the rest went (2026-11-06)
- This machine (Java, the forge, worktrees, test slots, JVM crashes, the start-up race) and the Create Aeronautics spike: `docs/machine.md`.
- Commands and GameTests: the `gametest` skill (`.claude/skills/gametest/SKILL.md`).
- In-game client checks, the test client's helper commands, photo mode as a diagnostic and JEI recipe screenshots: the `client-test` skill.
- Placeholder art and the art workflow: the `art` skill.
- The state on 2026-10-31 and 2026-11-02, with what was built by then and seen in a client: `docs/history.md`. Its machines line went to `docs/machine.md`, and its fault-check lesson to `docs/testing.md`.

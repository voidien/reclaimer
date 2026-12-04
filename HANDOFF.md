# Handoff notes

The current state of Void Reclaimer, and nothing else (the owner, 2026-11-28): what comes next, what waits on the owner, the owner's pages and the last full CI. Read `CLAUDE.md` first: it holds the project rules, the owner's standing rules and an index of `docs/design/`. What is finished is in `PROGRESS.md` (read only the part you need; `CLAUDE.md`, "New session?"); a PR's note and the fold put it there, never this file.

Last updated 2026-12-03.

## Where things stand (2026-12-03): read this first
**Next.** The build order is built through its last step (`docs/design/plans.md`, "Build order"; what was built, step by step: `PROGRESS.md`, "HANDOFF.md's finished history").
**Next is the UI redo (the owner, 2026-12-02):** the whole UI, aligned with Space Engineers; the answers, the plan and its open rows: `docs/design/ui.md`, "Redo (2026-12)". Built in that plan's order through the Body tab (2026-12-03): every machine on the standard, the Fabricator, the body's inventory panes and the Body tab's titles. The Control Panel is at 16 of 64: stage A and the grid chain are in; next are its 9 ready PRs (control-rows-payload, names-kept-on-break, generator-switch, block-identity, drone-index, readout-for-block, control-setting-api, marker-base, grid-carriers), held for the owner's go after this fold; vanilla kit 3 is at 9 of 22. Agents run on the tiered rule (`docs/agent-tiers.md`, trial to 2026-12-05). Black holes Phases 4 to 6 are built: the look (the stretch of 2026-11-28 to 29), the orbit catch-up, its switch `ships.catchUpOrbits` now on (the stretch of 2026-11-29 to 30), and the Matter Extractor with Exotic Matter (the same stretch, on the recommended defaults: its numbers are question rows `n1130a-bh6-*` on the Running Decisions page). Still under way: the known-issues sweep of `docs/known-issues.md` (asked 2026-11-22; under way since the stretch of 2026-11-28, worst for a player first, one branch per issue: what is left is that list, by area, and by the stretch of 2026-11-28 to 29 most of it is accepted, waits on the owner or is in the T14's lane; the issues that are really design questions are rows on the Running page, and the T14 takes CC: Tweaked, Machines and materials and Earth).

**The Next list:**
- Levelling a held body with a block waits on the owner's own flight (held bodies 6.2 is built).
- `docs/approved-ideas.md`, "Build it", holds i089 (a frame-rate look on the owner's own machine), i036 (art for the globes) and the T14's CC items. i021 and the turn-chain fuzz stay there with the owner's answers to build nothing for now (11-16, 11-20); i144 and i112 are built as far as they fit.
- **A LAN look owed (the stretch of 2026-11-30):** an orbit catch-up sends every player it carries the hull's change of speed (`AddSpeedPayload`, bh5-catchup-kick). What it rested on is now settled: Sable does not carry a flyer with a vessel, measured in the test client (2026-11-30b, `docs/design/ships-and-stations.md`, "The ship layer"), its hook on the client's teleport handler sets no speed, and a move the server makes of a flying player no longer reads as G-force on their client (client-teleport-no-g). What is left is to see a real catch-up's kick in a client, best a LAN guest's (known issue bh5-catchup-on): `debug flight`'s added-speed line against the photo facts' `Client: added speed`.
- **The owner's perf asks of 2026-12-01 and 12-02 are built and landed.** On 12-02: the ship miniature's normal worked out once, the held client tick (57 to 44 µs a frame at rest, a sweep made anew 2,944 to 1,042 µs), the energy bench and the Hull Battery on the cap cache, a deep-space chunk saved before its biomes (0.77 to 0.015 ms a write), the body's accent pass replayed (the parts layer 12% less in `perf_parked`) and the Dyson sky (81 µs less at the peak); each note has its numbers. The 12-01 client looks are done (`client-looks-1202`). Left: the body host's renderer, now the cost in `perf_parked` (`n1202b-perf-body-host-render`, Later), and the orbit scene's decks losing their orbit in a dust cloud (known issue `client-looks-1202`).
- **The T14 runs only the full CI** (the owner, 2026-12-03: usage is short): it sends "ack" and the hash for a due run, runs it and sends the result; its lane's work waits or goes to the Omen. Back on 12-03, it saw `share` and `stock` in a client (both as their notes say) and built the CC half of n1129j-catchup-event (cc-caught-up, landing after its CI run).

**The full mod review of 2026-11-06** (https://claude.ai/artifact/37fKWDEtjot1uaKyD2A4es; its calls: https://claude.ai/artifact/NRVwQp1Q4or8ceYdKQ6SRM): what is left of it is helper drones on ships and across dimensions, the T14's by the owner's audit answer.

**The owner's pages:** every default taken alone gets a row on the Running Decisions page, https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs (open rows grouped by topic). The audit of 2026-11-13 and its 13 answers: https://claude.ai/artifact/STtBuAoXGUd5GqvSmh1bFf. The Next Stretch Calls of 2026-11-16 and their 21 answers: https://claude.ai/artifact/2PV6mJoXsAiJyLqMb46gb6.

**Playable?** Yes: a survival run in a client went from the Mech to the Starship (2026-11-22), on to the first Dyson launch and a belt line (2026-11-23), and through to Earth and a restored sector, in ten legs, with machines set by command in places and some items given. What was played and what was given, leg by leg: `PROGRESS.md`, "HANDOFF.md's finished history", and the playtest entries it names; what was never played: `docs/known-issues.md`.

**Full CI** last ran green on b8631bc59 (2026-12-03, on the Omen, 1353 s: batch order seed 148832319; the run due after d1f5d8b09, while the T14 was offline). When it runs, who runs it, how the count moves and the record of runs: `docs/testing.md`, "CI". The count of game-code merges since is read from git, never written here: `python3 tools/ci_due.py --status`.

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

## HANDOFF.md's finished history, moved out on 2026-11-28 (handoff-current-state)

The owner's word of 2026-11-28: `HANDOFF.md` holds only the current state. Its standing rules moved into `CLAUDE.md` ("The owner's standing rules"), and what it said of finished work is here, word for word as it stood on 2026-11-28 (its older lines are in `docs/history/`, the files named `handoff-built-...`).

- **What moved where.**
  - `CLAUDE.md` gained "The owner's standing rules": every bullet of `HANDOFF.md`'s section of that name, word for word but for pointers that said "this file" or "above". Two did not move there: "Waiting on the owner" is state and stays in `HANDOFF.md` as its own section, with the open forge row in front; and the CC: Tweaked peripheral rule was a true duplicate of the one under "Design docs" (its words are the last line of this entry). The docs rule now says `HANDOFF.md` holds only the current state and finished work goes to `PROGRESS.md` through a PR's note and the fold; the T14's first-start sentence stays in `HANDOFF.md`.
  - `HANDOFF.md` keeps: what comes next, the Next list (with "two-lane verify with memory caps" as a later idea), what is left of the mod review, the owner's pages, a short "Playable?", the last full CI, and what waits on the owner. 16,913 characters became about 5,900.
  - `ContextSizeTest`: `CLAUDE.md` may be 27,000 characters (it was 17,000; it is 26,215) and `HANDOFF.md` 8,000 (it was 17,000): 35,000 together where it was 34,000, and a session reads both at its start either way.
  - Pointers followed: the `decision-page` and `away-work` skills, `tools/ship.sh`'s messages, and the guard mod's note about `PROGRESS.md` (0.4.1, a pointer only; no refusal changed).
- **The two-lane verify measurement is recorded** in `docs/testing.md` ("CI"): about 55 s faster a verify, 2.6 GB of memory left free on the Omen, not adopted.

**The finished history, as `HANDOFF.md` held it:**

- 1. The build order is built through its last step. Step 8 (drifting asteroids and lightning, 2026-11-19; the modular body and the jump drive, 2026-11-20) and step 9, the Colossus (all fifteen calls of its page, the shell last, 2026-11-21: `docs/design/body.md`, "Colossus"), are done, as are steps 6 and 7: far machine screens and drone takeover (2026-11-17), block wear and repair in all nine PRs of its plan (2026-11-17 and 18), and the watch drone and oxygen (2026-11-19), with gravity sync (i084, 2026-11-19).

- Held bodies 6.2, big bodies parked aboard, is built (2026-11-17); levelling with a block waits on the owner's own flight. i113 (the sweep counts a ship's turn, with a turn stop) merged 2026-11-17 (025fa7ba8). `docs/approved-ideas.md`, "Build it", holds only i066, i089, i021 and the T14's CC items.

- **While the T14 is down** the Omen takes its lane (standing rules below): CC item 11's programs. The Mag Clamp's recipe and the First Dust, First Structure and Diversified component tiers are built (2026-11-16).

- Step 5 (Fabricator step 3, components and the reprice) is built but for machine output and Forge Energy for a player's own job, kept out on purpose. Black holes Phases 1 to 3 are built (`docs/design/plans.md`, "Black holes"). The order this replaced: `docs/history/handoff-built-2026-11-08-to-15.md`.

- **Built in the last two stretches** (older ones, word for word: `docs/history/handoff-built-2026-11-22-to-23.md`, `docs/history/handoff-built-2026-11-20-to-21.md`, `docs/history/handoff-built-2026-11-18-to-19.md` and, before them, `docs/history/handoff-built-2026-11-08-to-15.md`):

- **2026-11-24:** the first hours replayed in a fresh world (`vrfirst6`, at its first iron), and small fixes. **A held Mech pinned on a rock**, its leaning box jammed between faces too steep to stand on, now stands (`TurnedSweep`'s jam rule), and "Held by the rock: Space lets go" shows after three seconds (`docs/known-issues.md`, "Held bodies").

- **The full mod review of 2026-11-06** (https://claude.ai/artifact/37fKWDEtjot1uaKyD2A4es; its calls: https://claude.ai/artifact/NRVwQp1Q4or8ceYdKQ6SRM) is worked through but for helper drones on ships and across dimensions, the T14's by the owner's audit answer (a chest on a loaded ship under a config speed; other dimensions refused). Two Spires no longer pay for one sector (`Spires.heldByOther`).

- **Playable?** Yes, to the Starship: on 2026-11-22 a survival run in a client went from the Mech to all four Starship items on real recipes and real machines (`PROGRESS.md`, "A survival run from the Mech to the Starship"). It was not unbroken: machines were set in place by command, and andesite, dust, the brass parts and redstone were given; finding redstone and mixing brass were never played (`docs/known-issues.md`). On 2026-11-23 the second leg went on from there to Dyson tier 1: one Dyson Swarm Satellite made by hand on the Deployer, Spout and Press, and launched from a Launch Controller run by one Solar Tracker Mk II (`PROGRESS.md`, "A survival run from the Starship to the first Dyson launch"); the Motor, the Circuit, graphite and dust were given. The third leg built that belt line: one belt turns a Micro-Alloy Sheet into a launched satellite in 86 seconds, and the 51st went up through it, for tier 2 (`PROGRESS.md`, playtest-belt-line). Legs four to ten (playtest-truss2, -truss-line, -after-lattice, -receiver, -earthfall, -return, -first-green): a first truss on the single rigs, the line re-tooled for trusses to tier 3 (44 of 50 by command), Coolant piped and the shell closed (1,987 of 2,000 by command), a Quantum Receiver made on that line, Earth reached and left again, and a sector restored. Before it, the survival run check of 2026-11-21 traced the path on paper and saw the first hour in a client.

**The rule dropped as a duplicate, as it stood:**

- **Every new block or item with state or actions gets a CC: Tweaked peripheral** in the same PR (`docs/design/ships-and-stations.md`, the `new-block` skill).

## Decisions pending (for the owner)
- **The caps are 27,000 and 8,000, not the 25,000 and 9,000 said beforehand.** With workflow rule 11 and the longer rule 8, `CLAUDE.md` came to 26,215 characters. Default taken: 27,000 for `CLAUDE.md` and 8,000 for `HANDOFF.md`, so the two together stay near what they were. Row `n1128d-da-context-caps` on the Running Decisions page (Keep / Undo it).

Mods row: n1128d-da-guard-pointer

Known issues: `CLAUDE.md` has under 800 characters of room, so the next standing rule needs a trim first: a rule that is how-to belongs in a skill. The guard's other refusal messages still say "(HANDOFF.md)" for rules that live in `docs/machine.md`; they name the wrong file, and were left for a mods change of their own.

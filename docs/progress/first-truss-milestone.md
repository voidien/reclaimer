## The first truss is a milestone, with a log and an objective (2026-11-24, first-truss-milestone)
**Asked by:** the owner, Running page row `n1123o-receiver-card` (answered 2026-11-24, a change from what I recommended: "A milestone at the first truss instead, with a log and an objective").

**Why:** a Quantum Receiver gives rotation from the first truss launched, and nothing named it before tier 3's log. Since 2026-11-23 a one-time hint card said so; the owner wants it as a milestone.

**Changed:**
- New milestone `first_truss` ("First Truss"), order 58, between Dense Swarm (52) and Structural Lattice (61): reached with Dense Swarm (tier 2) and one Dyson Shell Truss Module launched. It opens nothing. Its objective shows once tier 2 is reached: "0 / 1 truss module launched", hint "Reach Dense Swarm, and launch a Dyson Shell Truss Module". Its log: "Dyson Sphere: One truss in orbit": "One truss in orbit, and something down here could already drink from it. A Quantum Receiver would turn that into rotation, and more with every truss that follows." An advancement under Dense Swarm, with the Quantum Receiver's icon.
- New criterion type `void_reclaimer:dyson_trusses` (`count`), in `MilestoneCriteria`; `MilestoneContext` gains `dysonTrusses` (a thirteenth component; every older constructor still stands and reads 0, and `withDysonTrusses` sets it). `MilestoneProgress` and `MilestoneWhy` read it.
- `Dyson.set` checks milestones again when a launch passes a truss count some milestone asks for (`crossesTrussCount`, read from the registry, so a pack's count works too), as it does on a tier change; not on every launch.
- The built-in hint `first_truss` and its two lang lines are gone, with its generated file. The hint condition `first_truss` stays registered, for a pack's hints. A world that already showed the card keeps its id among the read hints (unknown ids are kept); a world that already has trusses and tier 2 reaches the milestone at the next check.
- `docs/progression.md` (row 7a), `docs/design/extension-points.md`, `docs/design/ui.md`.

**Extension points:** the criterion type `dyson_trusses`, in `docs/design/extension-points.md`.

**Defaults taken alone (on the Running page, `n1124d-first-truss-details`):** it waits for tier 2 (so the objective does not show from the first minute); order 58; it opens nothing; the title "First Truss"; the log's words are the card's with one clause added.

**Tests:** `DysonTrussesCriterionTest` (reached from its count upward; an older context has none; the count is kept; the milestone sits between the tiers and waits for tier 2, read from the generated files); `DysonGameTests.theFirstTrussIsAMilestoneAfterTierTwo` (not with satellites alone; one truss, which changes no tier, reaches it); `HintGameTests.theFirstTrussConditionReadsTheSphere` (the condition still reads the sphere, and no built-in hint uses it).

**Fault checks:** 4 of 4 caught. The generated `milestone/first_truss.json` asking for 2 trusses, and `Dyson.set` no longer checking at a truss count: `theFirstTrussIsAMilestoneAfterTierTwo` said "one truss launched after tier 2 did not reach the milestone" both times. `DysonTrusses.isReached` with `>`: `reachedFromItsCountUpward` failed. The generated file waiting for tier 1: `theFirstTrussMilestoneSitsBetweenTheTiers` said "it waits for tier 2". No reviewer: the record's change is additive (every older constructor stands) and the milestone opens nothing.

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in a later note.

**Known issues:** none new.

- Closes: n1123o-receiver-card

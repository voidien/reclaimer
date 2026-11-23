## The Dyson objective counts launches, not tiers (2026-11-23, objective-bar-launches)

The owner's answer on the Running page (row `n1123d-objective-bar-launches`, "Build it"). In the belt-line playtest "Dyson Sphere tier 1 of 2" stood at half with 1 satellite of 51, and "tier 2 of 3" read 67% with no truss launched.

**Built:** `DysonTiers.toward(tier, ...)` is what a tier asks for in launches: 1 satellite, 51 satellites, `latticeStart` truss modules, `shellTotal` truss modules. `MilestoneProgress.parts` takes the sphere's counts when its caller knows them (the server's `ObjectivesSync` does) and a Dyson tier's part then reads "1 / 51 satellites (tier 2)" with its share the launches' (2%), or "12 / 50 truss modules (tier 3)". A tier already reached is all of it however it was reached (trusses take over from satellites). With no counts (a context alone, as an addon's or a test's) the line and the share count tiers as before. Four lang lines; `docs/design/ui.md` and `machines-and-materials.md` say so.

**Tests:** `DysonTiersTest.aTierAsksForSatellitesThenTrussesAndNeverCountsPastItsNeed`, `ObjectivesTest` (`aDysonTierCountsLaunchesWhenTheSpheresCountsAreKnown`, `aDysonTierAlreadyReachedIsAllOfItHoweverItWasReached`, `aDysonTierWithNoCountsStillCountsTiers`), and the GameTest `ReplicatorGameTests.theDysonObjectiveCountsLaunches` (what a player past Starship is sent with one satellite up).

Faults caught, three of three after green baselines: the share put back at a half ("the bar is the launches', not half ==> expected: <0.019607844> but was: <0.5>"), tier 2 asking for 50 ("tier 2: fifty-one ==> expected: <Toward[have=1, need=51, trusses=false]> but was: <Toward[have=1, need=50, trusses=false]>"), and the server passing no counts (the GameTest: "tier 2's objective with one satellite up: null at -1.0 (want [1, 2, 1, 51] at 0.0196), of [Dyson Sphere tier 1 of 2, ...").

Client look: in the playtest world (51 satellites, no truss, tier 2) the Codex Journal's panel first read "Structural Lattice 0%: Dyson Sphere tier 2 of 3: 0 / 50 t...", cut before "truss modules", so the line was turned round; it now reads "0 / 50 truss modules (tier 3)" whole, at 0%. The pinned objective there is Earthfall, which comes first.

**Defaults taken alone:** the count comes first and the tier after it in brackets, as the other objectives start with their numbers; "1 satellite" and "1 truss module" have their own singular lines; `MilestoneContext` (public API) is left as it is, the counts come beside it.

The known-issues line "The Dyson objective's bar counts tiers, not launches" (playtest-belt-line) is deleted.

- Closes: n1123d-objective-bar-launches

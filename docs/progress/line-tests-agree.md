## 2026-12-23: Three ship tests follow two earlier changes (`line-tests-agree`)
- The full check of the whole line failed three tests that no single branch had run.
- `theFirstShipFliesOnItsOwnSunlight` and `theSchematicStarshipGivesPrintsAShipThatFlies` charged the First Ship from empty for 20 seconds. Since `wired-plate-shares` its side thrusters fill as fast as its two engines, so the engines held less by then: it flew 5.5 blocks in 4 seconds, where it had flown 8.7. The tests charge it for 26 seconds now, and it flies 7.1. Its engines hold 4,200 FE by then and burn that in two seconds, so the distance is a measure of the charge, and the tests ask for 6 blocks. With the lighter plates of `shape-weight` it flies 8.6.
- `aShipWithSomethingDockedStaysBehind` gave its clamp a docked block out in the world, which no game makes. Since `clamp-holds-on` a clamp forgets a block that is not its own ship's. The test now names one of the ship's own blocks.
- `own-arm` wrote `first_person` into the Diver's and the knight's body files by hand, and not into the specs in `tools/art/models/` that make them, so the next export would have dropped the arm. The specs say it now.
- Tests: the three above, and `tools/art/models/test_models.js`; no game code changed.
- 2 of 2 faults caught: the docked block's (run with those of `shape-weight`) and engines at half their push.
- Not seen in a client: only tests.
- Known issues: none.

## Tests: aero-leftover-ships, the ship_crash and showcase tests remove their ships (2026-12-18, aero-leftover-ships)

- Found (a cold run of the aero suite's `ship_crash` batch, the deep-space Showcase exhibits and `ShowcaseEarthAero` on 9197accdb, all 13 passing): `VR_LEFT_SHIPS` after 7 batches. `ship_crash` left `vr_test_158000`, `vr_test_158400` and `vr_test_158800` (the three tests built on `crashShip`, which never removed its ship; `VR_LEFT_SAVED_VESSELS` then had all three unloaded and kept, to load again with their chunk), and `showcase_ship_ion`, `showcase_gravity_deck`, `showcase_station` (two), `showcase_ship_helm`, `showcase_station_anchor` and `showcase_propulsion` each left their `Showcase ...` ships (`ShowcaseChecks.check` never removed them; only the two Earth exhibits did).
- Fix: `crashShip` removes its ship when the test's check ends, failed or not (`try`/`finally`); `ShowcaseChecks.removeShips(site)` (moved from `ShowcaseEarthAeroGameTests`, which now calls it) removes an exhibit's ships after the second census, before its last assert, so a failed rebuild check cleans up too.
- After: the same run (13 passed, every one of those batches run) logs no `VR_LEFT_*` line at all; before it logged 8 (7 `VR_LEFT_SHIPS`, 1 `VR_LEFT_SAVED_VESSELS`).
- Seen on the way: `tools/gametest.sh aero ...,ShowcaseAero` runs the 7 generated exhibit tests (the filter matches their holder's class name) yet ends with status 3, saying the term matched no test (`VR_FILTER_NO_MATCH` reads the test names, `showcase_<id>`, not the class); not fixed here.

Tests: the same 13 aero tests, cold, before and after (`tools/gametest.sh aero "aShipCrash,aLightShipRammed,aCrashingShip,aGentleShipBump,ShowcaseAero,ShowcaseEarthAero"`). No fault check: the change is test cleanup with no new check; the harness's `VR_LEFT_SHIPS` lines are the before and after.
Not seen in a client: test-only.
Closes: n1201d-aero-leftover-ships
Left: the filter's false no-match for generated tests (above).

## Decisions pending (for the owner)
- None.

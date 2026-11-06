## Docs: the area design docs match the code again (review step 5, part 2)
- The full mod review (2026-11-06) found the area docs behind the code. Each line below was checked against the code before it was rewritten.
- `docs/design/world-and-dust.md`: respawn names the "Restore at" cards and the wreck; charge is sunlight times the body's solar rate, raised by a Solar Core with each Dyson tier, with no batteries or chargers yet; top speed comes from the body and the Afterburner, with RCS Jets for side braking; the Dust Sensor works only in a sensor slot.
- `docs/design/plans.md`: "Danger" and "Remote control" no longer say nothing is built; signal math is used by `link/Signal`.
- `docs/design/replicator-and-tools.md`: milestones are the `void_reclaimer:milestone` datapack registry, not an enum; nothing drops at death, the body stays as a wreck.
- `docs/design/body.md`: the Ship and Shuttle open at Starship, the Titan at Dyson tier 3.
- `docs/design/machines-and-materials.md`: the phase sections are marked with what came later: the Launch Complex replaced the Mass Driver (its three blocks have no recipe), power beams are drawn, veins exist, the Data Monolith, the Cloud Collector and the Starship milestone are built; pointers to the Launch Complex and Cargo Railgun sections.
- `docs/design/earth.md`: a ship can cross the portal whole (`earth/ShipPortalTravel`).
- `docs/design/ships-and-stations.md`: a "Done, Station Anchor A1" entry; "To come" names A2, the hold, only.
- `docs/progression.md`: the Fabricator's screen, recipes and grid are in (storage links and auto-crafting next); the Objectives panel is done.
- `replicator/Milestones`: Diversified's javadoc says what it opens (Solar Core, Electrolyzer, Spinner, Cloud Siphon), not the Backup Core.
- `docs/progress/ship-event-guards.md`: the fault "the guard catches nothing", re-run alone, crashed the test server inside the physics step, so it is caught.
- `extension-points.md`, `structure.md`, `toolchain.md` and the skills are a third PR.

## Ideas for the owner
- **The Diversified log still introduces the Backup Core** (`ModLangProvider`, its log text), which now opens at First Dust. A lore rewrite is yours to word; until then it reads out of order.

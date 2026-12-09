## Machines: the swarm's logs at 100, 250 and 500 satellites (2026-12-08, swarm-logs)

- Three milestones with logs in the owner's words, approved as drafted (rows n1206f-swarm-log-100/250/500, 2026-12-06): `dyson_swarm_100` "A Hundred Sails", `dyson_swarm_250` "Upkeep" and `dyson_swarm_500` "Full Swarm". They count satellites launched ever, worn-out ones included (row n1206f-swarm-log-count), through a new criterion type `dyson_launched` (`count`), read from `DysonSphereData.launched()` (satellite-wear) into a new `MilestoneContext.dysonLaunched`. They open nothing.
- Orders 56 (after tier 2, before the first truss), 62 (just after tier 3) and 104 (just after tier 4), so each sits in the AI log near when it comes, and each is an objective in its turn ("%s / %s satellites launched, worn-out ones included"). In the milestone tab they are a branch of their own after tier 2, the satellite payload their icon, the 500 a goal.
- A launch re-checks milestones only when it passes a count some milestone asks for (`Dyson.crossesLaunchedCount`, as `crossesTrussCount`), so the 100th satellite gives its log at once, without a tier change.
- API: `MilestoneContext` gains `dysonLaunched` (a record component, the old 13-value constructor kept as an overload) and `withDysonLaunched`; the criterion type is listed in `docs/design/extension-points.md`.
- Tests: `DysonLaunchedCriterionTest` (unit: the count; an older context has none and the count is kept by `withReached` and `withDysonTrusses`; the objective line; the three generated files' counts and orders); `DysonGameTests.theSwarmsLogsCountSatellitesLaunchedEver` (99 worn and none alive is no log, one launch gives the 100 log with one satellite alive, it stays when that one wears, 150 more give the 250 log and not the 500).
- Seen to fail (`tools/fault.py`, 6 of 6 caught): in the unit test, the count asked for as "more than" ("expected true" at 100), `withDysonTrusses` dropping the launched count ("expected 7 but was 0") and the objective line on the truss key; in the GameTest, the context fed the live satellites in place of launched ever (no 100 log with 99 worn and one alive), the launch's re-check left out (no log at the 100th launch), and the 250 file asking for 400.
- Not seen in a client: the logs and the objective line use the screens every milestone uses.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208j-swarm-log-ids, OPEN) The milestone ids are `dyson_swarm_100`, `dyson_swarm_250` and `dyson_swarm_500`, and the criterion type `dyson_launched`: ids are saved in player data, so they are yours to rename before a release. Other options: `swarm_100` and so on; `hundred_sails`, `upkeep`, `full_swarm`.
- (n1208j-da-swarm-log-orders) Orders 56, 62 and 104 place each log beside the tier it most likely comes with, and make each an objective in its turn (the 100 log shows among the three objectives after tier 2, beside the first truss). Layout; decided alone.
- (n1208j-da-swarm-log-titles) Log titles "Dyson Swarm: A Hundred Sails" and so on, in the tier logs' "Dyson Sphere: ..." style; hints "Launch 100 Dyson Swarm satellites, worn-out ones included". Wording; decided alone.

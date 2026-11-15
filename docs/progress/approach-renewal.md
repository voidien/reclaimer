## A renewed approachDock keeps its wait count (2026-11-15, tests only)
- Closes the rest of the known issue of "A docking approach's wait count gets its own test" (2026-11-14): "Still untested: a renewal keeping the count. It is `HelmBlockEntity.scriptApproachDock` returning early, before a new command's reset, which only an aero GameTest with a computer reaches." The test computer the other approach tests use reaches it: no real computer is needed.
- `AeronauticsGameTests.aRenewedApproachDockKeepsItsWaitCount` (aero suite, X 374,000): the vessel waits off a clamp with no signal, as in `aScriptsApproachDockGivesUpOnAClampThatStaysNotReady`, and the script gives `approachDock` again every 100 ticks while it waits. Each renewal is kept, and the command still ends `not_ready`, once, within 650 ticks of the first tick the rig read the ship as waiting.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): `scriptApproachDock` setting `approachWaited` to 0 before it renews the command fails it, "given again every 100 ticks while it waited (from tick 18), the command was told []: a renewal started the wait again".
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR I's "The wait has an end", names the test and the unit test beside it. The `gametest` skill's restart bullet gains a line from today's Anchor pair: an After half reads what it checks before it tidies up, since setting a station down lets its Anchor go and empties its chest.
- `HANDOFF.md`: the full CI on `a8647f055` (after anchor-restart, a restart-test change) was green in 1008 s on the Omen, 37 restart tests in 2 lanes; the count is 1 (the Machine readout landed after it).
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.

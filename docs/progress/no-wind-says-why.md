## no-wind-says-why: a wind turbine in deep space says there is no wind there (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L23. Since `no-wind-in-space` (2026-11-27) a wind turbine of Create: Advanced Electricity finds no wind in deep space and stands still, but nothing said why: used with an empty hand it showed the addon's own line, "Wind turbine: wind 0 % · 0 FE/t".

- **`mixin/WindTurbineSaysNoWindMixin` (new, in `void_reclaimer.compat.mixins.json`).** At the head of the addon's `WindTurbineBlock.use` (which its `useItemOn` reaches): on the server, in a level with no wind for turbines (`StormInSpace.wind`), with an empty hand and a turbine's block entity there, it shows "Wind turbine: there is no wind in deep space, so it stands still here" on the action bar, in the addon's own colour, and the use is done. Anywhere else, or holding something, the addon's code runs as before.
- Lang: `message.void_reclaimer.wind_turbine.no_wind`. Design doc: `world-and-dust.md`'s wind line. Known issues: L23 deleted.
- **Test.** `SpaceGameTests.aTurbineInDeepSpaceSaysThereIsNoWind`: a turbine in deep space and one on ruined Earth, each used with an empty hand by a test player there; the first tells ours, the second the addon's own `wind.` line.

Faults caught: 2 of 2 (`tools/fault.py`): the wind check dropped from the mixin (the turbine on ruined Earth then told its user our line, not the addon's), and the addon's own answer left in (`cir.setReturnValue` gone: the turbine in deep space told its user both lines).

Not seen in a client: two looks (`w35-look.sh`, `w35-look2.sh`) did not reach the line. In deep space the teleport to the turbine's spot was refused ("that position is not loaded"), and in the overworld the shot shows the turbine placed but no use reached it before the shot. The line is the GameTest's: `aTurbineInDeepSpaceSaysThereIsNoWind` reads it from the test player's action bar. A look with a turbine placed in front of a player already in deep space is owed in the next client batch.

## Decisions pending (for the owner)
- None. The wording is decided alone under the trial: row `n1128o-da-no-wind-line` on the Running page.

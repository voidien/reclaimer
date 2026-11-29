## no-wind-says-why: a wind turbine in deep space says there is no wind there (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L23. Since `no-wind-in-space` (2026-11-27) a wind turbine of Create: Advanced Electricity finds no wind in deep space and stands still, but nothing said why: used with an empty hand it showed the addon's own line, "Wind turbine: wind 0 % · 0 FE/t".

- **`mixin/WindTurbineSaysNoWindMixin` (new, in `void_reclaimer.compat.mixins.json`).** At the head of the addon's `WindTurbineBlock.use` (which its `useItemOn` reaches): on the server, in a level with no wind for turbines (`StormInSpace.wind`), with an empty hand and a turbine's block entity there, it shows "Wind turbine: there is no wind in deep space, so it stands still here" on the action bar, in the addon's own colour, and the use is done. Anywhere else, or holding something, the addon's code runs as before.
- Lang: `message.void_reclaimer.wind_turbine.no_wind`. Design doc: `world-and-dust.md`'s wind line. Known issues: L23 deleted.
- **Test.** `SpaceGameTests.aTurbineInDeepSpaceSaysThereIsNoWind`: a turbine in deep space and one on ruined Earth, each used with an empty hand by a test player there; the first tells ours, the second the addon's own `wind.` line.

Faults caught: FAULTS.

Client look: LOOK.

## Decisions pending (for the owner)
- None. The wording is decided alone under the trial: row `n1128o-da-no-wind-line` on the Running page.

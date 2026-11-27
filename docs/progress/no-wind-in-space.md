## no-wind-in-space: the addon's wind turbines find no wind in deep space (2026-11-27)

The owner's answer on row `n1127a-wind-turbines-in-space` ("No wind for the addon's turbines in deep space"). Create: Advanced Electricity's wind turbines worked out a wind from the game time, their height and the free air round the rotor, in any dimension, so a turbine in deep space made power from air that is not there.

- `StormInSpace.wind(level)`: everywhere but deep space. `mixin/WindInSpaceMixin` asks it before a turbine's once-a-second sum: in deep space the wind is set to none (a turbine that had some tells its clients once, as the addon does) and the sum is skipped. What a turbine makes follows from its wind alone, so it makes nothing and its rotor stands.
- Ruined Earth and every other dimension keep the addon's own sum.
- Tests: `SpaceGameTests.theAddonsTurbinesFindNoWindInDeepSpace` (two real turbines, one in the overworld that must find wind, one in deep space that must find none); `StormInSpaceTest.theAddonsTurbineStillWorksItsWindOutInOnePlace` (the hooked method and fields are still in the addon's class, and the mixin is in the common list).
- `docs/design/world-and-dust.md`: the rule, beside the storm's.

Client look: in a copy of the save, a small wind turbine set in deep space read `Wind: 0.0f, Energy: 0` three seconds on; the same block set in the overworld at y 200 read `Wind: 0.6491905f, Energy: 500`.

Faults caught: 2 of 2 (the rule answering "wind everywhere": "a turbine in deep space found wind 0.9511346"; the mixin off the list: the same, 0.9449895).

Known issues: a turbine in deep space says nothing about why it stands still (the addon's own goggles text is not ours).

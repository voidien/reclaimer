## Rain no longer dims the sun in deep space (2026-11-23, space-rain-sun)

Built from the owner's answer of 2026-11-23 on the Running row `n1123h-space-rain-sun`: "Build it: the sun in deep space never dims in rain". The playtest's fourth leg had a Launch Controller on one Solar Tracker Mk II stand still with a truss loaded, in rain nothing showed (`playtest-truss2`).

**What changed:**
- **Sunlight in deep space is read without the weather.** Vanilla's rain and thunder still run there unseen, and still darken the sky the game keeps (5 in clear weather, 7 in rain, 8 in a thunderstorm: a panel's light of 10 fell to 8 and to 7). Everything of ours that runs on sunlight now takes off the clear-weather number in deep space: Solar Trackers, Solar Panels, the Backup Core's charging, the Greenhouse, and the body's and the helper drones' own charging (`machine/Sunlight.skyDarken`, `SolarOutput.clearSkyDarken`). A tracker gives its full stress and a panel its 10 FE a tick in any weather.
- **Other dimensions** read vanilla's number as before. Ruined Earth has no vanilla weather (`EarthWeatherMixin`).

**The small choice, taken alone:** the weather itself still runs in deep space, as the answer says (the other option, clear weather for good, was not ticked). Anything else that asks the level whether it rains there still hears yes; nothing of ours does.

**Tests:** `SolarOutputTest.theClearSkyIsDarkenedByTheTimeOfDayAlone` (noon 0, midnight 11, deep space's fixed time 5, which is the full sun of 10), and the GameTest `SolarPanelGameTests.aStormInDeepSpaceDoesNotDimTheSun`: with rain and thunder full, vanilla's number rises, and a panel's light and the body's share of sunlight stay what they were in clear weather; the overworld in a storm at noon is still read with vanilla's number.

**Fault checks** (`tools/fault.py`, four, each caught and read):
- Vanilla's number read in deep space again: "a storm in deep space dimmed a panel's light from 10 to 7".
- The clear-weather number read everywhere: "the overworld's storm at noon darkens its sky by 5, and its sunlight is read with 0".
- The body's charging left on vanilla's number: "a storm in deep space dimmed the body's sunlight from 0.6666667 to 0.46666667".
- The sum scaled to 15, not 11: the unit test's midnight read 15.

Not seen in a client: nothing a player reads changed; a panel's and a tracker's goggles show the same lines with the clear-weather numbers.

The known-issues line "While vanilla's rain runs in deep space" (playtest-truss2) is deleted.

- Closes: n1123h-space-rain-sun

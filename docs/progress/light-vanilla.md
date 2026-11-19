## Lightning PR 1: no vanilla rain or thunder on Earth (2026-11-19)

Build order step 8, lightning, first PR. The Lightning Calls page (rows `n1119h-light-*`, all answered as recommended on 2026-11-19) asked first to check whether vanilla weather reaches Earth and, if it does, to switch it off, so the coming Thunderstorm is Earth's only lightning and a healed sector stays safe ground (row `n1119h-light-vanilla`). A throwaway GameTest had shown it does: Earth's level has skylight, so it follows the overworld's weather, which cycles though nobody is there, and a healed sector, being plains, got vanilla rain, vanilla lightning and its fire.

- New `mixin/EarthWeatherMixin`: on ruined Earth, `ServerLevel.advanceWeatherCycle` holds the level's rain and thunder at none and does nothing else. So `isRaining()` and `isThundering()` read false there, vanilla spawns no bolt and no snow, and no rain packet goes to Earth's players. Other levels are as before.
- GameTest `AcidDrizzleGameTests.vanillaRainAndThunderNeverReachEarthWhenTheOverworldStorms` (batch `earth_weather`, alone, as the overworld's storm reaches every test plot): the overworld storms for 120 ticks, which the test checks, and Earth's rain and thunder stay at 0.
- The known issue "A healed sector gets vanilla rain and thunder…" is gone from `docs/known-issues.md`; `docs/design/earth.md` ("Weather") says why.
- Next: the Thunderstorm itself (rows where, target, rate, blocks, rod, monolith, body, warn, data).
- Seen to fail (1 of 1, `tools/fault.py`): with the mixin's Earth check off (`if (false)`), the GameTest failed with "Earth followed the overworld's storm: rain 1.00, thunder 1.00".
- Not seen in a client: server weather only, which the GameTest reads directly; nothing a player sees changed but the vanilla rain that no longer falls.

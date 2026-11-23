## A vessel under a world roof weathers today: a GameTest pins it (2026-11-23, `weather-aboard-roof-test`)
From the idea `t1123b-weather-aboard-roof` (the Omen's request of the 23rd, test only, no game code; the idea stays open for the owner). `BlockWeather.openAbove` reads the heightmap at the block's own position, and aboard a vessel that is a column of its plot, where only the vessel's own blocks stand, so a roof in the world over a vessel on Ruined Earth is not seen. Read from the code first (`Ships.worldCentre` is used only for the drizzle's strength); this PR shows it in play.

`aVesselUnderAWorldRoofWeathersTodayBecauseTheCheckReadsItsOwnColumn` (`RuinedEarthShipGameTests`, the aero suite, its own spot at x 136 000) builds a vessel on Ruined Earth (two Gondola Hull blocks side by side, a stone block over the first), assembles it, puts a stone slab in the world five blocks over it, and calls `BlockWeather.weather` with roll 0 and chance 1e9 on:
- the vessel's hull block with nothing over it on the vessel: it **wears one stage** (today's behaviour, pinned);
- the vessel's hull block with the stone block over it: it stays whole;
- a Gondola Hull block in the world under the same slab: it stays whole (a roof shelters a world block, as `earthsWeatherWearsABlockUnderTheOpenSkyOnly` shows).

Before the checks it reads, and fails on, the setup: the world column over the vessel is higher than the vessel, its plot column is open, the planet is unrestored and Acid Drizzle is on. Everything is read and the ship, the slab and the control block are removed before any assert. The spot is off the planet's 1024-block square (as the other aero tests' are), where `Sectors.at` is `NONE` and the drizzle is `1 - fraction`; the on-planet sector rule is the world test's. If the owner decides a vessel under a roof is sheltered, the first check flips and the idea says what to change (`openAbove` would read `Ships.worldCentre`).

Seen to fail: three faults, each caught with its own message. `openAbove` reading the vessel's world column, "the vessel under the world roof did not weather (stage 0)"; `openAbove` always true, "a world hull block under the roof weathered (stage 1)"; a vessel block always open, "a vessel hull block under a block of its own vessel weathered (stage 1)". The test passed cold on the good code in 20 ticks.

Not seen in a client: a GameTest only, nothing a player reads or sees changed.

Known issues: none new; one line in `docs/known-issues.md` ("Block wear": a vessel under a roof in the world weathers), and the line on random ticks aboard a vessel now names this test.

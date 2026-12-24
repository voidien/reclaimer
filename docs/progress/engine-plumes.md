## 2026-12-24: a firing thruster shows its plume (`engine-plumes`)
- A Chemical, Ion or RCS Thruster and a Bio Engine showed nothing when they fired. Each now has a plume in its own colour, as long as it burns hard, and a nozzle that glows and cools.
- The server tells clients in 5 steps, in the block's own update: a stronger burn at once, a weaker one after 6 ticks, so a hold's pulses send nothing new. Nothing is saved, and the protocol is unchanged.
- Drawing one costs about 7 microseconds a frame (`/vrclient framecost 120`, the headless client).
- Tests: `EngineLookTest`, `ThrusterGameTests.aFiringThrustersPlumeIsSentToWhoSeesIt` and `aBurningChemicalThrustersPlumeIsSentToWhoSeesIt`.
- Client look (2026-12-24): all four kinds firing on a stand, and the ship scene flown forward, sideways and up: the thruster that fires is the one that pushes. The Bio Engine's green was made deeper, as it turned yellow against Earth's sky.

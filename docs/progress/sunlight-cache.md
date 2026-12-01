## Energy: the body looks at the sun once a second (2026-12-01)
- Answers n1201a-g-low-tick-costs (the owner's answer: cache the body's sunlight look for a second, the recommended option).
- **Why:** the body's energy tick called `EnergyTicker.sunExposure` every tick, and when the body stands in sky light that look runs `Ships.hullOverhead`, a ray from the eyes to the top of the world (about 2,000 blocks in deep space, more re-clips under world blocks, and Sable checks its ships along each one). A Helper Drone and a Solar Panel already look once a second.
- **What changed:**
  - `energy/SunLook` (new): the last look, as a record of the answer, the game time and the level. `SunLook.due` says when to look again: a second later (`LOOK_TICKS`, 20 ticks), in another level, or when the clock went back. It is pure, with no config, so the unit tests read it.
  - `ModAttachments.SUN_LOOK` (new): a transient player attachment holding the last look, neither saved nor synced, so a body that loads or respawns looks on its first tick.
  - `EnergyTicker.bodySun(player)` (new) is what the energy tick charges on: the cached answer, looked at again when it is due. `sunExposure` itself is unchanged and still looks every time; the weather's `open_sky` exposure (once a second already) and the tests keep calling it.
  - What a player notices: a hull that comes over a body shades it within a second rather than on the same tick, as for drones and panels. Coming out from under a hull starts the charge within a second too.
- **Docs:** `docs/design/world-and-dust.md`, the Charge line, says the body looks once a second.
- **Tests:**
  - Unit: `energy/SunLookTest`: a look holds for 19 ticks and is stale at 20; a clock that went back looks again; no look yet means the first tick looks; the second is 20 ticks.
  - GameTest: `StationGameTests.aShipsHullShadesABodyFromTheSun` (aero) now also reads `bodySun`: in the open it gives sun, and once the hull shades the body (the direct look reads 0), `bodySun` reads 0 within 20 ticks.
  - `fastTest` passed. `tools/fault.py`, one chain, both baselines green (the unit test and the aero GameTest), 3 of 3 caught:
    - `due` taking `>` for `>=` (a look holding 21 ticks): `SunLookTest` fails on "a look held past its second".
    - The energy tick never looking again after its first look: the GameTest fails on "the body still charges under a hull".
    - `LOOK_TICKS` 60: the GameTest fails on "the body charged on the open sky for 59 ticks under a hull, more than a second".

## Decisions pending (for the owner)
- None.

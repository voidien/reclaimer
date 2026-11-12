## A landed hull on Earth never sleeps: the cause (i119, 2026-11-12)

Found, not fixed: the fix is a change to `ship/motion` and to how the wind treats ships, so it waits for the owner's go-ahead. The failing GameTest `RuinedEarthShipGameTests.aLandedHullSleepsOnEarth` (aero) stays on the local branch `earth-rest` (`e69c9721`) and lands with the fix.

**The cause is two things together; either alone keeps the hull awake.**

| Run (a 2-block stone platform dropped three blocks onto stone at 98,008, 200, 3,008) | Result |
|---|---|
| as the code is, 800 ticks | never still once; 0.001 to 0.01 b/s; sinks to y 197.413 (it should lie at 197.5) and creeps sideways |
| `WindDrift`'s push off | awake, about 0.003 b/s, mostly downward |
| `ShipKeeper` off, and keeper and wind both off | awake, no change: the keeper has no part in it |
| the precision corrector off (wind on) | awake, about 0.000004 b/s; lies at y 197.497 and does not sink |
| the corrector and the wind both off | **asleep 55 ticks after the drop, and stays so; the test passes** |

- **The precision corrector** (`ShipPrecision.correct`): it takes any gap between where the hull is and where its speed says it should be, if under its rounding allowance (32 rounding steps plus 0.01 blocks; at 98,000 blocks out that is about a quarter of a block), for rounding, and teleports the hull to close it. For a hull lying on ground under gravity the gap is the ground holding it up, so every step the corrector puts the hull back into the ground and the contact throws it out again: it jitters, sinks about 0.08 blocks and creeps sideways (0.13 blocks in 40 s). This is likely true of any ship pressed against something by a steady force, not only on Earth; only Earth was measured.
- **The wind** (`earth/WindDrift`): it adds a push to every Earth ship every tick, moving or not. The ground's friction cancels it, but a body that is pushed every tick is never put to sleep.
- So on Earth `ShipRestedEvent` never fires for a landed ship, and a landed ship costs physics time for as long as it is loaded.
- Not measured: a heavier or larger hull; a hull on a slope; the same drop inside a gravity field in deep space; whether a ship held by a Station Anchor on Earth sleeps.

## Decisions pending (for the owner)
- **i119, the fix for a landed hull that never sleeps (2026-11-12).** Default taken: nothing changed in the game; the cause is written up. Proposed, as two small PRs: (1) the corrector stands down for a ship while what holds it back is steady (the gap points against its speed for several steps running), and takes its place as the truth again when it moves off; (2) the wind stops pushing a ship that has stayed nearly still for two seconds while the wind asked it to move (something holds it), and starts again once it moves. Other ways: the wind skips only ships touching ground (needs a contact check we do not have yet), or leave it (a landed ship stays awake; costs physics time only).

## Ideas for the owner
- The corrector pushing a held hull into what holds it may also explain small creeping of docked or clamped ships far from the origin; worth one GameTest (a ship pressed on a wall by a thruster in deep space) when the fix is built.

## Propellers: a speed bench, and why they push little (i041) (2026-11-14)
A test-only PR that measures i041 ("propellers push little": thrust 96 at 64 rpm moved a 120.8-mass balloon ship only 0.7 blocks a second). The new bench `RuinedEarthShipGameTests.aPropellerSpeedBench` (run it with `tools/gametest.sh aero aPropellerSpeedBench`, about 30 s on a warm server) flies the cross hull with Aeronautics' wooden propeller on a creative motor over ruined Earth at y 200. Every tick it takes off the hull's fall and spin, as a balloon would, and it logs the hull's speed along the propeller's axis each second for 30 s as `PROPBENCH` lines in `build/gametest-aero.log`. Its numbers repeat to the hundredth run to run. Nothing in the game changed.

What it measured (top speed after 30 s, blocks a second):

| Hull | Mass | Wind off | Wind on (`earth.windSpeed` 1.5) |
|---|---|---|---|
| Cross, 64 rpm | 10 | 4.94 | 2.67 |
| Cross, 128 rpm | 10 | 9.87 | |
| Cross, 256 rpm | 10 | 19.74 | |
| Iron arms, 64 rpm | 18 | 4.17 | 1.85 |
| Five stone behind the motor, in the intake, 64 rpm | 20 | 4.01 | |
| Five stone on top, 64 rpm | 20 | 4.04 | |
| Iron arms and a 5 x 3 x 2 iron block on top, 64 rpm | 138 | 1.20, still gaining | peaked at 0.65, then blown backwards (+0.44 at 30 s) |

- **Most of i041 is our wind.** `earth/WindDrift` moves every ship's horizontal speed 2% of the way to the wind's each tick (`FlightPhysics.WIND_COUPLING`). That is a change of velocity, the same for every mass, while a propeller's push is a force, so the heavier the ship, the more the wind wins. At about the T14's mass, the 138-mass hull peaked at 0.65 blocks a second (the T14 saw 0.7), and then the wind turned it round and carried it the other way.
- **With no wind, the top speed is in step with rpm.** It is about 0.077 blocks a second per rpm at this height, the same at 64, 128 and 256.
- **The intake and the face made no difference.** The ship's mass made a little: doubling it cost about 18% of the top speed and doubled the time to reach it.
- **A heavy ship is slow with the wind off too.** The 138-mass hull was still gaining at 1.2 blocks a second after 30 s. That is probably Earth's drag (0.09 in `dimension_physics/ruined_earth.json`), which holds a heavy ship back more than a light one; that was not checked.

`docs/approved-ideas.md`: i041 keeps its place in "Build it", with these numbers beside it, since the fix is the owner's call. `docs/design/earth.md` gains a line on what the wind does to a heavy ship. `docs/debug-commands.md` lists the bench.

## Decisions pending (for the owner)
- **How hard should the wind hold back a heavy ship (i041)?** Choices: scale `WindDrift`'s pull by the ship's mass (a light hull drifts as now, a heavy ship barely); use a weaker pull for ships than for the body; or leave it, so a heavy ship needs more propellers or rpm. **Default taken:** nothing changed; this bench only. Running page row `n1114m-i041-wind-mass`.

## Ideas for the owner
- **A drag sweep for the bench.** Run `aPropellerSpeedBench` with Earth's drag set to 0 in a test datapack, to show whether that drag is what keeps the windless heavy hull slow. It is one case, and it would settle the second half of i041.

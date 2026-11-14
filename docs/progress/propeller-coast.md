## Propellers: two coasts show Earth's drag grows with mass (i041) (2026-11-14)
A test-only follow-up to the propeller speed bench (`propeller-bench.md`). `RuinedEarthShipGameTests.aPropellerSpeedBench` gains two last cases, with the wind off and the motor still: the 10-mass cross hull and the 138-mass one (iron arms and a 5 x 3 x 2 iron block on top), each given 5 blocks a second along x (`COAST_SPEED`) and left to slow. Its timeout goes from 9,000 to 11,000 ticks. Nothing in the game changed.

What it measured (speed along x, blocks a second):

| Hull | Mass | Start | 1 s | 10 s | 20 s | 30 s |
|---|---|---|---|---|---|---|
| Cross | 10 | 5.00 | 4.57 | 2.03 | 0.83 | 0.34 |
| Iron arms and block | 138 | 5.00 | 4.57 | 2.03 | 0.83 | 0.34 |

- **Earth's drag is the same for every mass, as a change of speed.** Both hulls lose 9% of their speed each second, exactly `universal_drag` 0.09 in `dimension_physics/ruined_earth.json`, and they went the same 51.81 blocks. So, like our wind, Earth's drag is a force that grows with the ship's mass, while a propeller's push does not.
- **A still propeller adds no drag of its own.** The light hull, whose propeller is a larger part of it, slowed no faster than the heavy one.
- **The bench's windless top speeds fit one line.** At 64 rpm, 1/v = 0.155 + 0.0047 x mass (4.94 at mass 10, 4.17 at 18, 4.01 at 20, 1.20 at 138, which the line puts at 1.24). That is what a push that falls off with the ship's speed, to nothing at about 6.4 blocks a second, gives against a drag of 9% a second. With it, the time to reach top speed is about 2.6 s at mass 10 and 9 s at mass 138, close to what was measured. This is a fit to four points, not a reading of Aeronautics' code.
- **So the second half of i041 is Earth's drag.** With no wind, a heavy ship's top speed falls roughly as 1 / (1 + mass / 33) of the propeller's 6.4 at 64 rpm.

`docs/design/earth.md` and i041 in `docs/approved-ideas.md` gain these numbers; the bench's row in `docs/debug-commands.md` names the coasts.

## Decisions pending (for the owner)
- **Should Earth's air hold back a heavy ship less (i041, the drag half)?** Choices: lower `universal_drag` in `ruined_earth.json` (every ship and loose rock then coasts further; at 0.03 the 138-mass hull would reach about 2.7 b/s at 64 rpm by the fit); let the drag thin with the air like the pressure does (more drag as sectors are restored); or leave it, so a heavy airship needs more propellers or rpm. **Default taken:** nothing changed; measurement only. Running page row `n1114n-i041-earth-drag`.

## Ideas for the owner
- **A propeller tuning bench as a debug command.** `/void_reclaimer debug propbench <rpm> <mass>` would print the fitted top speed and time to reach it, so a recipe or balance change to airships can be checked without a GameTest run.

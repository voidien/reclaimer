## 2026-11-16: air weakens an Ion Thruster
An approved fill-in from the Space Engineers answers (`docs/design/plans.md`): ion engines are for space. In Sable's air an Ion Thruster keeps only part of its push, for the same energy.

- **The rule:** `ThrusterMath.airShare(pressure, inFullAir)`: all of its force in vacuum, `ionAirThrust` (config, 0.2 by default, like Create Propulsion's thrusters at sea level) in full air (pressure 1, a restored Ruined Earth), and in a straight line between. An unreadable pressure counts as space.
- **Where:** `ElectricThrusterBlockEntity` has `airShare()`, 1 by default (the RCS Thruster is not weakened); `IonThrusterBlockEntity` reads `DimensionPhysicsData.getAirPressure` where it is in the world (on a ship, where the ship is now), once a second. Both its push and `maxForce()` (what a Helm counts on) take the share; its draw does not, so in air it pays the same FE for less push. CC's `getForce()` reads the push, so it shows the air too.
- **Goggles:** a lit Ion Thruster in air says "Air weakens it: N% of its push here" (`goggles.void_reclaimer.thruster.in_air`); the client hears the share in the block's update tag.
- **Earth:** restoring a sector thickens its air, so an Ion Thruster there gets weaker as Earth heals (thin air 0.5 gives 60%; restored, 20%): the opposite of props and balloons.
- **Tests:** `ThrusterMathTest.airWeakensAnIonThrusterFromFullInSpaceToItsShareInFullAir` (space, full, half, thicker, below vacuum, NaN, the share's ends); GameTest `ThrusterGameTests.anIonThrusterIsWeakInAir` (on the Ruined Earth: the push and `maxForce()` are the air's share of the full force, the FE drawn is the full rate, and the goggles say why).
- **Faults seen to fail:** `IonThrusterBlockEntity.airShare` returning 1 fails the GameTest on "in air of 0.288… it pushes 60.0, not 46.17" (the Ruined Earth's air at y 200, unrestored); `ThrusterMath.airShare` without its NaN guard fails the unit test on "an unreadable pressure is space, never a NaN force" (`tools/fault.py`, 2 of 2 caught).
- Docs: `docs/design/ships-and-stations.md` ("Ion Thrusters in air"), `docs/design/earth.md` ("Air"), `docs/design/plans.md` (fill-ins line and the SE answers).

## Known issues
- None new.

## Decisions pending (for the owner)
- **Ion Thruster in air, how weak (default taken alone, 2026-11-16):** in full air it keeps 0.2 of its push (`ionAirThrust`), like Create Propulsion's thrusters at sea level. Other choices: weaker (0, ion does nothing in air) or milder (0.5).
- **Ion Thruster in air, push or energy (default taken alone, 2026-11-16):** air weakens the push and leaves the draw, so in air it pays the same FE for less. Other choice: it draws less too, so it is only weaker, not wasteful.
- **Ion Thruster in air, thin air (default taken alone, 2026-11-16):** the share goes in a straight line with Sable's pressure, so the unrestored Ruined Earth's thin air (0.5) leaves 60% and Ion Thrusters get weaker as Earth heals. Other choice: a step (full below some pressure, the share above it).
- **RCS Thrusters in air (default taken alone, 2026-11-16):** not weakened: they are small and steer, and a ship on Earth still needs to turn. Other choice: weaken them by the same share.

## Ideas for the owner
- None new.

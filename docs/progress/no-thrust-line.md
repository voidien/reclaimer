## A body with no thrust says so (2026-11-21, `no-thrust-line`)
Found in the first-hour pass, part 7 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). A Drone that swaps its Drone Hull for a Mech Torso on a Core Mk II becomes a Mech with no thrust at all: its thruster modules rode the rotor arms, which come off with the hull, and a Mech carries thrusters only on its shins and feet. The Body tab said "Accel 0.000 · 0 b/s", but out of the screen the readout right of the hotbar said "Dampener ON" and 0.0 b/s, and W did nothing.
- **The line:** the flight readout's status line reads "NO THRUSTERS" ("NO THR" when narrow) in the warning colour when the body's acceleration is nothing (`Handling.of(player).acceleration()`), in place of the dampener's state or "TOO HEAVY". Only "THRUSTERS OFFLINE" (no power) comes before it (`FlightHudLayer.statusKey`, which takes the new `thrust` flag).
- `docs/design/ui.md` says so, beside "Gravity felt".

Tests: `FlightHudStatusTest.aBodyWithNoThrustSaysSo` (unit, new): no thrust reads `no_thrusters` in open space and before "too heavy" in a field; no power still comes first. The older cases take the new flag as true.

Client look: (2026-11-21, w21, world vrmech1: a Mech of torso, head and pelvis on a Core Mk II, 1280 x 720) W held: "0.0 b/s" over "NO THRUSTERS" in the warning colour, right of the hotbar; `quick.sh hud` at all eight sizes, "NO THR" at the smallest (320 x 240).

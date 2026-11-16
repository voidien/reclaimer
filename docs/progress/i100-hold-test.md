## 2026-11-16: the Helm's hold settles on Create Propulsion's thrusters (i100, first step)
The first step of i100 ("The Helm over Propulsion's thrusters", `docs/design/ships-and-stations.md`; the owner's answer `n1113j-i100-not-built`: build it): before a Helm commands Propulsion's thrusters, a test that its speed hold settles on them alone, as they answer late (a ten-tick start-up; thrust worked out again every 1 to 10 ticks) while the holds expect an answer the same tick.

- **Test:** `PropulsionHoldGameTests.theHelmsHoldSettlesOnPropulsionThrusters` (aero suite, at 125,000 / 200 / 3,000 in deep space): a 3 by 3 by 3 of stone with a `createpropulsion:creative_thruster` at each end, one pushing each way along x, switched to `PERIPHERAL` mode. Each tick it runs the Helm's own hold (`ThrustAllocator.holdRequest` with `HelmBlockEntity.HOLD_DEADBAND` and `HOLD_RAMP`, then `ThrustAllocator.throttles`) toward 2 blocks a second along +x, as a script's velocity command does, and hands each throttle to its thruster with `setDigitalInput`, the way Propulsion's CC peripheral does. Over the last 60 of 300 ticks the ship must be within 0.2 of that speed. Seen to fail with the hold's sign turned round in `ThrustAllocator` (`tools/fault.py`).
- **Measured:** on a ship of mass 58 it overshoots to 2.31 and is within 0.004 of 2.0 from tick 45 on, every thruster shut. A thruster's push trails its input by about five ticks both ways (up through the start-up, down as it fades). So the late answer does not break the holds. The test logs its trace as `PROPULSION_HOLD` in `build/gametest-aero.log`.
- **Build:** Create Propulsion (MIT) is now `compileOnly` too (`build.gradle`, `docs/toolchain.md`); it stays a required runtime dependency. `HelmBlockEntity.HOLD_DEADBAND` and `HOLD_RAMP` are public, so the test uses the Helm's numbers. Nothing in the game changes: the Helm does not command Propulsion's thrusters yet (the next i100 steps, with the reviewer and a full CI, as the owner asked).

## Decisions pending (for the owner)
- None new.

## Ideas for the owner
- None new.

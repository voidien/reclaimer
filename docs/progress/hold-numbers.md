## CC: the position hold's numbers are server config (n1112l, 2026-11-12)

`holdPosition` and `approachDock` closed on their spot by five numbers fixed in code (`PositionHold.Rules.DEFAULT`). They are now the server's, in the `ship` section of the config:

- `helmHoldClosing` (1.0; 0.05 to 10): the speed asked for each block of distance left, blocks a second.
- `helmHoldTopSpeed` (8.0; 0.1 to 1,000): the most the hold ever asks for. `helmSpeedCap` still holds above it.
- `helmHoldBraking` (0.5; 0.05 to 1): the share of the thrusters' braking the approach counts on.
- `helmHoldArrived` (0.01; 0.001 to 1): how near its spot, in blocks along each axis, the vessel counts as there.
- `helmHoldDamping` (4; 0.5 to 64): how gently an axis with weak thrusters closes: for each block left, no faster than its weaker thrust over this.

The last two were first left in code; **the owner's answer of 2026-11-12, "Make arrival and damping config too"**, put them in.

The defaults are the old numbers, so nothing flies differently. `Autopilot` and `PositionHold` stay pure: the Helm's tick builds a `PositionHold.Rules` from `Config` (`Rules.of`) and hands it to the command on its `Autopilot.Situation` (a new last part, `hold`; the older constructors give the code's defaults). The damping's default is four times the dampener's ramp: a much lower value can swing a weak ship past its spot, and the config's tooltip says so.

Docs: `docs/design/ships-and-stations.md` (item 2, G), `docs/CC_PERIPHERALS.md` (`holdPosition`); the five config names and tooltips are generated (`en_us.json`).

**Tests:** unit `PositionHoldTest.aServersNumbersChangeHowTheHoldCloses` (all five numbers) and `theConfigsDefaultsAreTheCodesOwn`; GameTest `AeronauticsGameTests.theServersTopSpeedHoldsAScriptsHoldPositionDown` (aero, X 366_000, a batch of its own since it sets a config value every Helm reads).

**Seen to fail** (`tools/fault.py`): six faults, six caught (the last two for the arrival distance and the damping: `Rules.of` dropping each, the unit test). The Helm handing the autopilot the code's own numbers instead of the config's (the GameTest: "with the hold's top speed at 0.5 the ship went 5.69 blocks a second on its way"); `HoldPosition` ignoring the vessel's numbers; `ApproachDock` ignoring them; `Rules.of` dropping the braking share (the unit tests).

## Known issues
- No GameTest sets `helmHoldArrived` or `helmHoldDamping` in a running server: the Helm handing them over is one line beside the three that are tested, and the maths is in the unit test.

## Decisions pending (for the owner)
- **The ranges of the five hold numbers (n1112l).** Closing 0.05 to 10, top speed 0.1 to 1,000, braking share 0.05 to 1, arrival 0.001 to 1 block, damping 0.5 to 64. Wide on purpose; a closing speed far above 1, or a damping far below 4, can make a ship overshoot. Say if any should be narrower.

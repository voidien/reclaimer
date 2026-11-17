## The dead man's switch spares merged parts and gone plots (n1116r-deadman-merged-part, n1116r-deadman-lingering)
- These are the owner's answers on the Running page (2026-11-16) to the two plausible findings of the review of 33b946fda.
- **Merged parts:** a thruster that leaves a Helm's list loses its stamp. It can leave because it was broken, merged into another's multiblock, or is no longer a Propulsion thruster. This happens in `PropulsionThrusters.dropGone`, which `take` now calls, and in `giveBack`, which clears a part's stamp but gives it nothing back.
- **Controllers only:** `lapsed` is true only for a controller, so a part with a stamp left on can never hold its new controller at 0.
- **Gone plots:** `deadMan` leaves a thruster alone in a removed ship's lingering plot (`Ships.lingering`), as every other block entity of ours does.
- Tests: `PropulsionHoldGameTests.aThrusterThatLeavesTheHelmsListLosesItsStamp` and `theDeadManLeavesAThrusterInAGoneShipsPlotAlone` (aero).
  - Seen to fail with the stamp left on ("kept its stamp, 29").
  - Seen to fail with the guard left out ("set a thruster in a gone ship's plot to 0.0"). Sable did not throw there; the input simply changed.
- Not tested: `lapsed`'s controller check. A test would need a Propulsion multiblock, and building one means reading how Propulsion forms it, which the licence rule rules out. By the owner's briefing answer, it lands with the tests that can fail. It is on the Running page as `n1116x-deadman-part-untested`.
- No player text changed.

## Decisions pending (for the owner)
- **`n1116x-deadman-part-untested` (on the Running page):** the dead man's switch acts only on a controller now, but no test fails without that check. Default: keep it untested until a multiblock can be built in a test without reading Propulsion.

## Ideas for the owner
- None new.

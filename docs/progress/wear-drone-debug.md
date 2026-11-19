## 2026-11-18: `debug drone` shows a repair drone's work (block wear PR 8d)
The last part of PR 8, `wear-readout`: the reviewer's idea of a debug readout of a repair drone's work, which the owner took in the stretch's briefing.

- `/void_reclaimer debug drone` (`debug/DroneDebug`, `docs/debug-commands.md`): the helper drone nearest you within 32 blocks, as the server has it:
  - its id, place, job, mark and battery;
  - for a repair drone, also its phase and pad, the work in hand (mend or put back, where, the ticks worked on it), what its pad's storage lacks for the nearest work (8c), and the places it leaves alone, the soonest back first (at most 6), each with why and the seconds left.
  - A stuck repair drone and one with nothing to do look alike in the world; this tells them apart.
- `helper/HelperDrone`: a place left alone now keeps why (`Skip(until, why)`: "refused", "can't fly to its vessel", "no way round to it"), and `repairView()` gives the readout what the server has. Nothing saved changes.
- GameTest `HelperRepairGameTests.debugDroneShowsARepairDronesWorkAndWhatItLeftAlone`:
  - it finds the drone nearest within 32 blocks, and none from a corner 30 blocks off each way (42 away, inside the box looked in);
  - with dust in the pad's Dust Tank, a failing hull plating slab whose mend an addon refuses is tried, then listed as left alone, "refused", with the seconds left;
  - a ghost of hull plating, with none in the chest, is what the pad's storage lacks.
- Checks:
  - `HelperRepairGameTests` (all three tests) passes.
  - Faults, 4 of 4 caught: no reason kept for a refused place; the places left alone filtered the wrong way; the 32-block reach not kept to; the lack not given to the readout.

No decision for the owner: a debug tool, its reach (32 blocks) and length (6 places) are easy to change.

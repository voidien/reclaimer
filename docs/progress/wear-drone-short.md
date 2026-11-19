## 2026-11-18: a repair drone says what it is short of (block wear PR 8c)
The third part of PR 8, `wear-readout`, the reviewer's idea the owner took in the stretch's briefing.

- `helper/RepairWork.next` now gives a `Look`: the nearest work the pad's storage can pay for, and, with none, what the nearest of the rest wants (`RepairWork.Lack`):
  - for a worn block, the first kind of dust its mend is short of, in id order;
  - for a ghost, the first item its block is put back with that the storage lacks;
  - nothing for work that can't be done whatever the storage held: no longer worn, a player in the place, or a block Create can't place from an item.
  - The storage is still read once for the whole look.
- `helper/HelperDrone` syncs it (`REPAIR_WANTS`, a text `dust:<kind>` or `item:<id>`), sets it at every look and clears it when the pad is gone or the drone is given another job.
- Its mark says "Waiting wants Hull Plating" or "Waiting wants Metallic dust" (`client/render/HelperLinksRenderer`; lang `hud.void_reclaimer.helper.wants`, `wants_dust`).
- The pad's computer: `getDrones()` gives `wants`, `{item = "<id>"}` or `{dust = "<kind>"}`, on a repair drone that has it (`compat/cc/ChargingPadPeripheral`, `docs/CC_PERIPHERALS.md`; the row now also names the `repair` link it already gave).
- GameTest `HelperRepairGameTests.aRepairDroneShortOfWhatItsWorkTakesSaysWhat`:
  - With the pad's Dust Tank empty, a failing hull plating's mend wants Metallic dust, over the drone and to the computer.
  - With dust given it mends that hull whole, and then wants hull plating to put a broken one back.
  - With one in the chest it puts it back and wants nothing.
- Checks:
  - `HelperRepairGameTests` (both tests) passes.
  - Faults, 5 of 5 caught: nothing synced; an item lack told as dust; the lack kept once there is work again; the computer not told; dust kinds not in id order.
- Lang: `hud.void_reclaimer.helper.wants`, `wants_dust` (runData).

Not seen in a client: the mark's line is looked at with the other text of this stretch in one client check at its end. Not tested: the lack cleared when the drone is given another job.

## Decisions pending (for the owner)
- **It names what the nearest work lacks, the first kind of dust by id** (Running row `n1118c-drone-wants-which`). One thing to bring is easy to read over a drone. The other ways: everything every waiting job lacks, summed; or the dust kind short by the most.
- **The mark shows it only while the drone waits** (Running row `n1118c-drone-wants-mark`). A drone at work has what it needs for that job, and the line would only grow the mark. The other way: always, once known.

## 2026-11-18: a helper drone's repair job, its link (block wear PR 7a)
The owner's answers of 2026-11-18, asked directly before PR 7:
- the repair job's link is a Charging Pad, and the drone repairs every vessel within `helper.homeRange` (128) of it;
- it is paid from the pad's storage, as a Fabricator reads its storage;
- what it puts back is drawn from that storage as it works, never carried.

This part is the link, a change to what a drone and its item save. The work comes in 7b.
- `helper/HelperLinks`: a sixth field, `repair`, a Charging Pad's place, saved as `repair` in the item's component and in the drone's `links`. Links saved before it have no such field and load with none (`HelperLinksTest`). `withRepair` replaces every other link and keeps the dimension. Another job's link replaces the repair pad. `repairing()`; a pad alone makes `complete()`. The stream codec carries it to the client.
- `helper/HelperDroneItem`: sneak-use of a drone's item on a Charging Pad sets the repair link ("Repair job set: the vessels within 128 blocks of the Charging Pad at x y z, paid from the pad's storage"). The tooltip says "Repairs vessels near the Charging Pad at: x y z".
- `helper/DroneJobs.repair` and CC `setRepair(id)` on the Charging Pad: a computer gives a drone in reach the job round its own pad, with the same busy and owner rules as the other jobs. `job()` and `getDrones` say `repair`, with the pad as `repair`.
- `helper/Repairing` (pure) and `HelperDrone.tickRepairing`: the drone flies to its pad (`TO_PAD`) and waits there (`AT_PAD`, its mark "waiting"). With no Charging Pad where its link says (broken, or its chunk not loaded: it never loads one to look) it holds still (`NO_PAD`). The phase is synced (`REPAIR_PHASE`), not saved: a drone loaded again starts the job over, as it carries nothing for it. The link is synced too (`LINK_REPAIR`), for the client's marks: `LinkMarks` marks the pad ("Repairs round this pad") and heads there while flying to it; `LogisticsOverlay` shows it.
- Tests:
  - unit: `HelperLinksTest` (the repair pad replaces the rest, is saved and loads, an old save loads, travels to the client), `DroneJobsTest` (`repair`), `LinkMarksTest` (its mark and heading, the phases);
  - GameTest `CCDroneJobGameTests.aRepairDroneIsLinkedToAPadAndWaitsThere`: a computer's `setRepair` reads back; the link outlives the drone's save; a place with no pad is refused and the job kept; a sneak-use on a pad sets the item; the drone waits at its pad, and holds still once the pad is broken.
- Checks: the GameTest, the helper unit tests and fastTest pass. Faults 7 of 7 caught:
  - the link not saved;
  - the repair tick not run;
  - a broken pad still counted as there;
  - no sneak-use branch for a pad;
  - a place with no pad taken;
  - the job not read as `repair`;
  - the mark not waiting at the pad.
- Docs: `docs/design/plans.md` (PR 7 in two parts, 7a done), `docs/CC_PERIPHERALS.md` (`setRepair`), `docs/design/extension-points.md` (`Repairing.Phase` under "Fixed sets").

## Decisions pending (for the owner)
- **A repair drone whose pad is gone holds still where it is** (Running row `n1118b-repair-no-pad`). It keeps its job, so a pad put back in the same place sets it working again, and nothing is lost by breaking a pad for a moment. The other way drops the job, and the drone idles until it is linked again.

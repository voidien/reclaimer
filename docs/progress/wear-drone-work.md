## 2026-11-18: a repair drone mends and puts back the vessels round its pad (block wear PR 7b)
The work of the repair job whose link 7a built. The owner's answers of 2026-11-18:
- the drone repairs every vessel within `helper.homeRange` of its Charging Pad;
- it is paid from the pad's storage, as a Fabricator reads its storage;
- what it puts back is drawn from that storage as it works, never carried.

The parts:
- `helper/RepairWork`:
  - The nearest work to the drone that the pad's storage can pay for now: a worn block, or a ghost that can be filled (`Ghosts.fillable`: beside a block of its vessel), on any vessel whose block lies within `helper.homeRange` of the pad. Work the storage can't pay for is passed over.
  - A vessel's worn blocks are read from its loaded plot chunks only (`StationAssembly.blocksOf`), at most once in 40 ticks a vessel, whichever drone asks. A ghost is read only where its place is loaded (`helper/CLAUDE.md`).
  - `mend`: a stage, through `BlockWearStage.mend` with the new cause `void_reclaimer:drone` (so `BlockMendEvent` can refuse it). It is paid once mended from the Dust Tanks of the pad's storage (`DustLinks.blocksAround`, `DustPay`), a fifth of the block's worth as the Swarm takes (`SwarmMend.cost`).
  - `fill`: the ghost's block from the pad's containers (`StorageLinks`), Create's item requirement, so a double slab takes two. It is placed as Swarm printing places a block, and NeoForge's place event is asked with the drone as the placer: a refusal takes nothing. It never fills a place a player stands in.
- `HelperDrone.tickRepairing`:
  - At its pad the drone looks for work every `helper.pause` (40 ticks), flies beside it, and works `helper.repairTicks` (new, 20) at `helper.workDrain`. Then it mends a stage or puts the block back.
  - A block still worn, and still paid for, is worked on again. Then the next work; with none, it goes back to the pad to wait.
  - The work in hand is looked at again once a second: another hand may have done it, or the storage run out.
  - Work it can't get to (a vessel not loaded or too fast, a blocked route) and work refused are left alone for 30 seconds (see the reviewer's pass below).
  - Low battery sends it to charge as for any job.
  - The work in hand is not saved.
- **The reviewer's pass (before shipping).** It found no crash, and these defects, each fixed:
  - **Stuck behind a hull.** A worn plate of a closed hull got a hover spot inside the cabin, which no route reaches. The drone held still outside for good.
  - **Refused work tried forever.** A refused mend or fill (`BlockMendEvent`, a guarded place) was tried again every second. A refused fill placed and restored a block on a Sable plot each time.
  - **Repairs that went unpaid.** The repair came first and its payment's result was ignored, so a source that refused part-way gave repairs for free.
  - **Lag.** Each place looked at walked the pad's storage again, and every sub-level of the dimension was read.
  - **A test that couldn't fail.** The test's unloaded ghost lay out of reach, so the drone never came to it.
  - **An unreachable vessel first.** One too fast was taken again and again before work that could be reached.
  - **The mend event's docs.** They named only the Swarm.
  - The fixes:
    - The drone keeps a list of places it could not work on, not saved, and leaves each alone for `RepairWork.SKIP_TICKS` (600): a refused one, one whose vessel it can't fly to now, and one its route is blocked to.
    - It pays first and gives back on refusal: the dust (`DustPay.unpay`), or the blocks taken (back into the storage, dropped at the pad if it is full). A handler that gives less than it showed fails the fill.
    - A look reads the pad's storage once (`RepairWork.Storage`, counts by item kind). It reads only the sub-levels whose bounds come within reach of the pad (Sable's `getAllIntersecting`). A vessel's worn blocks are kept 100 ticks, not 40, and drones look a few ticks apart.
    - The test's unloaded ghost is in reach now, 16 blocks on in the plot (the next plot chunk, about 8 blocks from the pad in the world). The test also has a refused mend.
    - `BlockMendEvent` and its row say the drone's cause.
- `helper/Repairing`: two new phases, `TO_WORK` and `WORKING`. A drone at work reads as working; only `AT_PAD` and `NO_PAD` read as waiting.
- GameTest `HelperRepairGameTests.aRepairDroneMendsAndPutsBackTheVesselsRoundItsPadPaidFromItsStorage`, with the pad's reach set to 16:
  - With the pad's chest and Dust Tank empty, nothing is done and the drone waits at the pad.
  - Filled, it mends a failing hull plating 8 blocks off to whole for 0.45 Metallic and 0.15 Silicate, and puts a ghost back with one hull plating from the chest.
  - A vessel about 17 blocks off (12 east, 12 south), inside the box Sable is asked for vessels in, is left failing: the reach is measured from the pad, block by block.
  - A failing slab whose mend a test listener refuses (`BlockMendEvent`) stays failing, its dust is given back, and the drone goes on.
  - A ghost kept within reach at a place in a plot chunk that is not loaded is never read, and nothing is loaded.
  - The drone ends waiting at its pad.
- Unit test `LinkMarksTest` (the phases).
- Checks:
  - The GameTest, the helper unit tests and fastTest pass.
  - Faults on the fixed code, 7 of 8 caught. Caught:
    - the reach ignored (caught once the far vessel moved inside Sable's box);
    - no dust paid;
    - no block taken;
    - unpaid work not passed over;
    - the work never done;
    - the refund on a refusal dropped;
    - the skip after a refusal dropped (the drone then works the refused slab forever).
  - Not caught: the plot-read guards, as above.
  - Run beside the other helper and block wear tests, `aDroneFerriesIntoAndOutOfAStationAnchorsChest` failed. It fails the same on `main` and before 7a whenever the `HelperDrone` tests run by themselves: its third chest at x 90,312 is the spot of `aDroneCarriesPayloadsToTheLaunchController`, which clears a 15 by 15 pad there and removes drones within 40 blocks. In the full suite the two land in different groups. Not this PR's; its fix is a test-only PR of its own.
- Config `helper.repairTicks` (its tooltip by `runData`).
- Docs: `docs/design/plans.md` (7b done), `docs/CC_PERIPHERALS.md` (`setRepair`), `docs/design/extension-points.md` (the `DRONE` cause).

Known gaps:
- The route-blocked skip (a closed hull) and the "a player in the place" check have no test.
- The `isLoaded` guards before reading a ghost's place can't be shown by a fault, as `helper/CLAUDE.md` says of `outsideShips`: a ghost's place is always in a ship's plot, and with both guards removed a read of a plot chunk that is not loaded loaded nothing in the test either. The test keeps its in-reach unloaded ghost, which shows nothing is loaded.
- A drone at work on a block whose only free side is inside a closed hull now gives it up for 30 seconds and comes back to it. Choosing an outside side for the hover spot (`HelperSteering.workSpot`) would let it mend such a block at all; not built.

## Ideas for the owner
From the reviewer:
- **A debug readout of a repair drone's work** in the logistics overlay or `debug drone`: the place in hand, mend or put back, ticks worked, and what it passed over and why. Today a stuck or idle repair drone looks the same as one with nothing to do.
- **Say what a repair drone is short of**, on its mark or in CC ("wants hull plating", "no dust"), as the Swarm's message does. This fits PR 8, the readout.
- **Balance:** on Ruined Earth, weather wears blocks all the time, so a repair drone with a full tank is a steady dust drain. Blocks no recipe here makes are mended for nothing but battery. Worth a look before PR 9.

## Decisions pending (for the owner)
- **A repair drone takes the nearest work first, mends a block all the way to whole before moving on, and passes over work its pad's storage can't pay for** (Running row `n1118b-drone-repair-order`). The nearest first keeps its flights short, and a block left half mended would be looked at again anyway. The other ways: ghosts first (holes before wear), or the most worn first.
- **A repair drone works 20 ticks (a second) on each stage or block, at the battery cost of digging** (Running row `n1118b-drone-repair-pace`). It is as quick as two clicks of the Swarm and slower than printing. The other ways: slower (2 seconds), or as fast as the Swarm (no wait).

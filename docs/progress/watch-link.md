## 2026-11-19: the watch drone, PR 1: the link
**What:** the watch drone (build order step 7), a fifth Helper Drone job, from the Watch Drone Calls page (https://claude.ai/artifact/JEev6phxHyMF1nXhgm3RX8). The owner left the page unanswered and the briefing of 2026-11-19 said to take every row as recommended; the Running page's row `n1119d-pages-watch` lets the owner change that. The plan, three PRs, is in `docs/design/plans.md`, "Watch drone". This first one is the link, the phase and the hold at the pad. The drone warns of nothing yet: that is PR 2.

**Built:**
- **The link:** `HelperLinks.watch`, a Charging Pad, the seventh field, saved as `watch`. Links saved before it load with none. Like the repair pad, it replaces every other link, and any other job's link clears it. The item and the drone sync it (`HelperLinks.STREAM_CODEC` now uses NeoForge's `NeoForgeStreamCodecs.composite`, as vanilla's stops at six fields).
- **Set two ways:**
  - sneak-use of the drone's item on a Charging Pad with a Storm Scanner (`#void_reclaimer:modules/storm_scanner`) in the offhand; without the scanner the same use makes a repair link, as before;
  - `setWatch(id)` from a computer at the pad (`DroneJobs.watch`), which refuses a place with no pad.
- **The phase:** `helper/Watching` (idle, to the pad, watching, no pad), pure. It is not saved: a drone loaded again flies back to its pad.
- **The hold:** it flies to the pad, holds still there, and flies back if something pushed it out of reach. With its pad broken or the pad's chunk not loaded it holds still, and never loads the chunk to look (`helper/CLAUDE.md`).
- **What shows:**
  - its mark says it works while watching, and waits only with its pad gone;
  - a click on it says its phase (four lines `message.void_reclaimer.helper.status.watch_*`, through `LinkMarks.phaseWord`);
  - the item's tooltip names the pad;
  - the held item's HUD marks the pad ("Watches from this pad") and heads there only on its way;
  - `debug logistics` shows its pad and "watching, PHASE";
  - `getDrones` on the pad's computer gives job `watch` and the pad as `watch` (`docs/CC_PERIPHERALS.md`).
- `Watching.Phase` is listed under "Fixed sets" in `docs/design/extension-points.md`.

**Tests:**
- `HelperLinksTest.aWatchPadReplacesEveryOtherLinkAndIsSavedAndASaveFromBeforeItStillLoads`;
- `LinkMarksTest.aWatchDroneMarksItsPadHeadsThereOnlyOnItsWayAndSaysItsOwnPhase`, with a lang line for every phase;
- `WatchingTest` (the phases, moving and waiting);
- `DroneJobsTest.aWatchPadIsAWatcher`;
- GameTest `CCDroneJobGameTests.aWatchDroneIsLinkedToAPadAndWatchesThere`, at x 528 400. It covers `setWatch` and its read-back, a save and load, a place with no pad refused, the item with and without the scanner, the drone watching within 4 blocks of its pad marked as working, and no pad, marked waiting, once the pad is broken. A second drone linked to a pad in a chunk nobody loaded reads no pad, and the chunk stays unloaded.

Seen to fail (`tools/fault.py`, 5 of 5 caught):
- `withRepair` keeping the watch pad ("another job's link left the watch pad in place");
- the item's scanner check dropped ("a sneak-use on a pad with no scanner set" a watch);
- the mark not asking the watch phase ("with its pad broken the drone is NO_PAD, marked WORKING");
- the tick not running the watch job ("the drone did not watch at its pad: TO_PAD");
- the pad lookup without its `isLoaded` guard ("a drone watching from a pad in a chunk that is not loaded loaded it").

Not seen in a client: the HUD mark and the click line are the repair drone's, with other words, checked by the unit tests against the lang file.

## 2026-11-19: the watch drone, PR 2: the warnings
**What:** a watch drone at its Charging Pad now warns, from the Watch Drone Calls page taken as recommended (`docs/design/plans.md`, "Watch drone"). It only warns; it never acts.

**Built:**
- **What it sees,** once a second while watching (`helper/WatchSight`, pure):
  - its level's weather by stage, as early as the Storm Scanner sees it: forming (due within 300 s, nothing picked yet), warning, active, and over once a warned or active storm ends. Weather that formed and then never came is no news;
  - debris rocks whose straight path, for the life they have left, comes within `helper.watchRange` (new config, 64 blocks) of the pad. One already within it counts. `DebrisRock.ticksLeft()` is new.
- **When it tells:** once per change, never every second. Rocks are told when they come after 10 s with none, so one storm's rocks make one line. A drone that leaves its pad and comes back tells what is going on again; nothing of it is saved.
- **Who hears** (`helper/WatchWarnings`):
  - an action-bar line naming the pad (five lines `message.void_reclaimer.helper.watch.*`, the storm by its name);
  - to anyone within `helper.watchRange` of the pad;
  - to its owner wherever the relay network reaches them, by the far-screens rule (`Signal.fromBody`: a lit Relay's, a Range Module's or a seat's range).
- **Computers:** the pad has `listen()` and `stopListening()`, and a listening computer gets `vr_watch` with the kind, the weather's id, the seconds and the rock count (`docs/CC_PERIPHERALS.md`).
- **Addons:** `api/event/WatchDroneWarningEvent`, cancellable, before each warning. Cancelled, nobody is told, and the change still counts as told. Its `Kind` is under "Fixed sets" (`docs/design/extension-points.md`).
- The redstone signal from the pad is the next PR (`watch-signal`), then the HUD rock marks.

**Tests:**
- `WatchSightTest`: the stages and their seconds, news once per change (a storm that never came is not "over"), rocks on course (passing wide, flying away, gone before it gets there, already here), and the rocks' quiet spell.
- GameTest `CCDroneJobGameTests.aWatchDroneTellsEachChangeOfTheWeatherAndRocksOnCourse` (batch `watch_weather`, x 528 800). A drone watches from a pad, with a player 6 blocks off and its owner 300 blocks off with no relay network:
  - forming, warning and over are told to the computer and to the near player, in order;
  - a warning cancelled by a test listener reaches neither;
  - the storm's end names the storm;
  - a rock passing 8 blocks over the pad is told with its count;
  - the owner, out of reach, reads nothing.

Seen to fail (`tools/fault.py`, 6 of 6 caught):
- weather that formed and never came told as over ("weather that never came was told as over");
- the rocks' quiet spell dropped ("rocks forgotten after 1 quiet seconds");
- the range ignored, so everyone in the level hears ("the owner, far off with no relay network, read [...forming, ...]");
- the event's cancel ignored ("a cancelled warning was told");
- the rock's course measured too tight ("a rock on course told the computer [vr_watch, top, over, ...]");
- the storm's name dropped at its end ("the end of the storm told the computer [vr_watch, top, over, null, 0, 0]").

Client look (2026-11-19, the stretch's client pass): a Helper Drone item sneak-used on a Charging Pad with a Storm Scanner in the offhand, then released, flew to the pad and showed "Watches from this pad" and Working; `weather start void_reclaimer:debris_storm` put "Watch drone at 0 64 -6: Debris storm in 30 s, take cover" on the action bar, beside the weather's own line at the top. The rocks' line was not caught in a shot.

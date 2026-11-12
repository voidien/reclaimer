## A helper drone at work on a low battery says so (i165, 2026-11-12)

- `HelperStatus.WORKING_LOW`, added after the six older values so the synced bytes keep their meaning. `HelperStatus.of` takes a sixth flag, `low`: the battery is under `helper.homeBelow`, the level a drone leaves to charge at. It shows only on a drone at work; blocked, waiting, idle and a trip to charge read as before. A drone with somewhere to charge turns for home at that same level, so the mark is seen on a drone that found no Station Core or Charging Pad in `homeRange`.
- The mark reads "✓ Working, low" in caution amber (`HelperLinksRenderer`); new lang key `hud.void_reclaimer.helper.mark.working_low`.
- Tests: `LinkMarksTest.aLowBatteryShowsOnlyOnADroneAtWork`; `HelperDroneGameTests.aDronesLinksAndMarkAreSynced` sets a working drone's battery under the level and waits for the mark. Fault check (`low = false` in `HelperDrone.markNow`) ended "Caught: 1 failed."
- **Not seen in the game:** the amber "✓ Working, low" over a drone.

## Decisions pending (for the owner)

- **When "Working, low" shows (i165).** Default taken: under `homeBelow` (20%), the level a drone goes to charge at, so it marks a drone that has nowhere to charge. The idea's words were "before the drone turns for home": an earlier warning (say from 30%) needs a new number, which is yours. Also: the mark keeps the ✓ of the idea's wording, in amber; ▲ would match the other caution marks.

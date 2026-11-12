## Tests: a watch of a ship's history that outlasts what the history keeps (approved idea i139, 2026-11-12)

`ShipHistory` keeps 40 ticks (`KEPT`). A test that read it once at its end lost a peak when its 20 watches took 42 game ticks under load (2026-11-06), and the fix then was to fold the history in by hand at every watch. Tests only; `ship/motion` is not touched.

- **`gametest/ShipWatch`**: `ShipWatch.of(ship, since)` copies the ship's samples from after game tick `since`, what the history still has of them at once and then every tick as it comes, until `close()` or until the ship is gone. `samples()` gives them oldest first. It is filled after every level tick from the history itself (`TestEventListeners.watchShips`, lowest priority, so after the history's own sample), which only the GameTest server has on its bus.
- **Where the idea put it:** the idea's text said `ShipHistory.watch(ship, since)`. It is a class of its own in `gametest/`, so nothing a player runs holds test state.
- **`ShipSpeedLimitGameTests.pushIntoPlate`** (the five push tests) reads the pushed deck's highest top and both decks' furthest tick through two watches, once, when its watches end; `highestTop` and `furthestInATick` take a watch's samples. The same ticks are read as before.
- The `gametest` skill says to use it.

**Tests:** `ShipWatchTest` (unit, in `fastTest`): only ticks after the start; overlapping reads add each tick once; 100 ticks through a history of 40; a tick sampled again replaces its first sample; a gap stays a gap. `ShipHistoryGameTests.aWatchHasEveryTickLongerThanTheHistoryKeeps` (main): a drifting deck watched for 60 ticks has every one, in order, where the history has 40, and a closed watch stays as it was.

**Seen to fail:** 4 of 4 faults caught (`tools/fault.py`): ticks from before the start taken; a tick sampled again kept twice; the watch not filled each tick ("40 samples over 60 game ticks"); a closed watch going on ("65 samples, 60 when it was closed").

## Ideas for the owner
- **`ShipWatch` for the `approachDock` rig and the anchor tests**, which sample a ship from their own tasks: the same skipped ticks can hide a peak there. Not looked at one by one.

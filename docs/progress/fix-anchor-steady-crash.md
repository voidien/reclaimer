## Fix: the Anchor's steady-push test could crash the GameTest server
- `AnchorHoldGameTests.aSteadyPushIsPaidForBitByBit` asked for its 80 nudges in a loop of `helper.runAfterDelay(tick, ...)` from inside a delayed step. That grows the framework's map of delayed steps while `GameTestInfo.tickInternal` walks it; when the map is rebuilt the walk can throw a `NullPointerException` ("this.wrapped is null") and the whole server stops. It did on the T14 in the verify of CC events PR 5 (batch `anchor_steady`, main at 341b8bc4); it does not every run, since it hangs on where the steps land in the map.
- Now each nudge asks for the next, with a new lambda each time, and the reckoning comes three ticks after the last, as before. Nothing in the mod changes.
- The `gametest` skill's gotchas say so.
- Checked: the test passes 5 times running; `AnchorHoldGameTests` passes whole.

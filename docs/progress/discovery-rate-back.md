## 2026-12-21: Discoveries come again after their rate was 0 (`discovery-rate-back`)

Found by reading the code in the known-issues sweep.

- With `discovery.rateScale` at 0 each discovery was planned for never, and that plan was saved: with the rate raised again, no comet, rock shower, cloud bloom or wreck ever came by itself in that world.
- Setting the rate to 0 let one more of each come, which had been planned before, though the config says "0 never by themselves".
- Each entry's plan is now looked at once a second (`DiscoverySchedule.replan`): never at a rate of 0, and planned anew once the rate, or a pack's `every_seconds`, is back above 0. A world saved with such plans mends itself. Gaps, starts and what is saved are unchanged.
- Tests: `DiscoveryScheduleTest.anEntryIsPlannedAnewAsTheScaleGoesToZeroAndBack`, `DiscoveryGameTests.discoveriesComeAgainOnceTheRateIsBackAboveZero`.

Not seen in a client: no words or drawing changed.

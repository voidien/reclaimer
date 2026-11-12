## Test: every block that holds items drops them when broken (2026-11-12)
The owner's yes to idea i106 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `StationGameTests.everyBlockThatHoldsItemsDropsThemWhenBroken` (aero suite): each of the 14 blocks of `HOLDERS` is set in the world with 5 nuggets, broken, and must drop exactly 5 (a railgun's spill counts as its flight). The twin of `everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`; a new block that holds items goes in `HOLDERS` and gets both.
- Test-only; nothing in the mod changes.

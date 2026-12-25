## 2026-12-25: an Intake's smallest scoops are tested (`intake-crumbs`)
- What an Intake scoops in a second can be less than the millibucket a fluid tank takes: it waits as a crumb for the next look. That rule had no test (`usable-answers`, "Not tested"). It moved from the block entity to `IntakeScoop.fill`, unchanged, so a plain tank can be asked.
- Tests: `IntakeGameTests.aLittleDustAtATimeStillFillsAFluidTank`: ten scoops of 0.4 millibuckets are 4 in the tank with nothing lost, and a tank of water takes none.
- Seen to fail: 3 of 3 faults caught (`tools/fault.py`).
- Not seen in a client: nothing a player sees changes.

## Tools, a test that an agent's card counts only the window's messages (2026-12-05, mission-card-all-copies-fix)
- **Why.** A review finding on mission-card-all-copies: nothing tested that a card's cost is cut to the window (the choice logged as n1205a-da-mission-card-all-copies-1). The earlier "window dropped" fault broke the shared `collect.priced_agent`, so the Agents-line test caught it; dropping the window from the card's call alone passed all 339 tests.
- **What changed.** Tests only, in `tools/test_mission_collect.py` (`MainSessionCost`): the window test now also checks the workflow agent's card (500,000 output, not the 1,500,000 of the whole transcript), and the subagent all-copies test gets a message from before the window in its older copy, which the card must leave out. No code changed: re-checked, both card calls already pass the window. No line on the page or in the notes explains a gap between the lane sums and the Agents line (re-checked), so none to change.
- Seen to fail (`tools/fault.py` through `tools/light.sh`, each failure read): the workflow card's call alone given an endless window (1500000 != 500000, in the window test); the subagent card's call alone given an endless window (5500000 != 1500000, in the subagent test).
- Not seen in a client: tests only.

## Decisions pending (for the owner)
- None.
